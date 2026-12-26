package org.kylebeep.legacyconnector.extras.ores;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Redraws ore textures that use the one pattern all of the game's ores had up to 1.16 (coal, iron, gold, redstone and diamond were the same 41 pixels in other
 * colours, and most mods recoloured them) with the pattern of one of today's ores, in the mod's own colours. Works on plain ARGB pixels, 16 by 16.
 */
final class OreShapes {
    static final int SIZE = 16, PIXELS = SIZE * SIZE;

    /** The game's ores whose patterns are handed out. */
    static final List<String> SHAPES = List.of("coal", "copper", "iron", "gold", "redstone", "lapis", "emerald", "diamond");

    /** The old pattern, a row a number, the leftmost pixel in the lowest bit (read from 1.7.10's diamond ore over its stone). */
    private static final int[] OLD = {0x0000, 0x00C0, 0x3010, 0x0180, 0x0000, 0x0C60, 0x0CF8, 0x0000, 0x0306, 0x0780, 0x0010, 0x1800, 0x3F00, 0x063C, 0x0000, 0x0000};
    private static final int OLD_PIXELS = 41;

    /** Of an ore's own pixels this share must lie in the old pattern, and of the pattern that share must be the ore's (grey spots of a grey ore are lost in stone). */
    private static final double INSIDE = 0.85, COVERED = 0.6;

    private OreShapes() {}

    /** A pattern: the pixels that are ore, darkest first, how dark each is (0 to 1), and the ore's own texture, whose stone is shaded around them. */
    record Shape(int[] pixels, double[] rank, int[] texture) {}

    /** The pattern of one of the game's ore textures on stone: what is not stone grey. Null when next to nothing is left. */
    static Shape shapeOf(int[] texture) {
        List<Integer> ore = new ArrayList<>();
        for (int i = 0; i < PIXELS; i++) if (!stoneGrey(texture[i])) ore.add(i);
        if (ore.size() < 16 || ore.size() > PIXELS / 2) return null;
        ore.sort(java.util.Comparator.comparingDouble(i -> light(texture[i])));
        int n = ore.size();
        int[] pixels = new int[n];
        double[] rank = new double[n];
        for (int first = 0; first < n;) {
            int next = first;
            while (next < n && light(texture[ore.get(next)]) == light(texture[ore.get(first)])) next++;
            for (int k = first; k < next; k++) {
                pixels[k] = ore.get(k);
                rank[k] = (first + next - 1) / 2.0 / (n - 1); // pixels of one colour stay one colour
            }
            first = next;
        }
        return new Shape(pixels, rank, texture);
    }

    /** Today's stone has greys from 104 to 143; the shading around an ore goes a little further. */
    private static boolean stoneGrey(int argb) {
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        double light = light(argb);
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) <= 10 && light >= 88 && light <= 165;
    }

    static double light(int argb) {
        return 0.299 * (argb >> 16 & 255) + 0.587 * (argb >> 8 & 255) + 0.114 * (argb & 255);
    }

    /**
     * The ore's own colours, darkest first, or null when the texture does not have the old pattern.
     *
     * @param hosts today's textures of the rocks an ore can lie in
     * @return the colours and which of the hosts it lies in, -1 for none (the texture is see-through around the ore)
     */
    static Ore read(int[] pixels, List<int[]> hosts) {
        int clear = 0;
        for (int p : pixels) if (p >>> 24 < 16) clear++;
        int host = -1, most = 0;
        if (clear < PIXELS / 2) {
            for (int h = 0; h < hosts.size(); h++) {
                int same = 0;
                for (int i = 0; i < PIXELS; i++) if (same(pixels[i], hosts.get(h)[i])) same++;
                if (same > most) {
                    most = same;
                    host = h;
                }
            }
            if (most < PIXELS / 2) return null;
        }
        List<Integer> colours = new ArrayList<>();
        int own = 0;
        for (int i = 0; i < PIXELS; i++) {
            if (host < 0 ? pixels[i] >>> 24 < 16 : same(pixels[i], hosts.get(host)[i])) continue;
            own++;
            if ((OLD[i / SIZE] >> i % SIZE & 1) != 0) colours.add(pixels[i]);
        }
        if (colours.size() < INSIDE * own || colours.size() < COVERED * OLD_PIXELS) return null;
        colours.sort(java.util.Comparator.comparingDouble(OreShapes::light));
        return new Ore(colours.stream().mapToInt(Integer::intValue).toArray(), host);
    }

    record Ore(int[] colours, int host) {}

    private static boolean same(int a, int b) {
        return a >>> 24 >= 240 && ((a ^ b) & 0xFFFFFF) == 0;
    }

    /** The ore in another pattern. {@code host}: the rock's texture, null for a see-through background; {@code stone}: it is the game's stone. */
    static int[] draw(Ore ore, Shape shape, int[] host, boolean stone) {
        int[] out = host == null ? new int[PIXELS] : (stone ? shape.texture : host).clone();
        for (int k = 0; k < shape.pixels.length; k++) out[shape.pixels[k]] = ore.colours[(int) Math.round(shape.rank[k] * (ore.colours.length - 1))];
        return out;
    }

    /** Words of a texture's name that do not say which ore it is. */
    private static final Set<String> NOT_THE_KIND = Set.of("ore", "ores", "block", "blocks", "deepslate", "nether", "netherrack", "end", "stone", "overlay", "tile", "vanilla", "side", "top",
            "poor", "rich", "dense", "legacy", "world", "underground", "overworld");

    /** Words that end in "ore" without being ores. */
    private static final Set<String> NOT_ORE = Set.of("core", "more", "store", "score", "before", "ignore", "restore", "explore", "shore", "chore", "bore", "snore", "pore", "spore",
            "fore", "adore", "galore", "lore", "sore", "wore", "tore", "yore");

    /** Whether a texture path names an ore, in a folder's name too ({@code ore/copper}). */
    static boolean isOre(String path) {
        for (String w : words(path)) if (w.equals("ore") || w.equals("ores") || endsInOre(w)) return true;
        return false;
    }

    private static boolean endsInOre(String word) {
        if (word.length() <= 4 || !word.endsWith("ore") || NOT_ORE.contains(word)) return false;
        for (String w : NOT_ORE) if (w.length() > 3 && word.endsWith(w) && !w.equals("tore") && !w.equals("sore") && !w.equals("lore") && !w.equals("more")) return false; // bookstore
        return true;
    }

    private static String[] words(String path) {
        String[] words = path.split("[^A-Za-z0-9]+|(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])");
        for (int i = 0; i < words.length; i++) words[i] = words[i].toLowerCase(Locale.ROOT);
        return words;
    }

    /** Which ore a texture shows, from its name: {@code ore/Ore_Tin}, {@code tinore} and {@code tin_ore_deepslate} are tin, whatever mod they are from. */
    static String kind(String path) {
        StringBuilder kind = new StringBuilder(), number = new StringBuilder();
        for (String w : words(path)) {
            if (w.isEmpty() || NOT_THE_KIND.contains(w)) continue;
            if (endsInOre(w)) w = w.substring(0, w.length() - 3);
            else if (w.length() > 5 && w.startsWith("ore")) w = w.substring(3);
            if (w.chars().allMatch(Character::isDigit)) number.append(w).append('.');
            else kind.append(kind.isEmpty() ? "" : "_").append(w);
        }
        return kind.isEmpty() ? number.toString() : kind.toString();
    }

    /** The pattern of a kind of ore: the game's own ores have theirs, any other gets one of them, the same in every mod and every start. */
    static String shape(String kind) {
        if (SHAPES.contains(kind)) return kind;
        int h = kind.hashCode() * 0x9E3779B9;
        return SHAPES.get(Math.floorMod(h ^ h >>> 15, SHAPES.size()));
    }
}
