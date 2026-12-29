package org.kylebeep.legacyconnector.extras.ores;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Redraws ore textures that use the one pattern all of the game's ores had up to 1.16 (coal, iron, gold, redstone and diamond were the same 41 pixels in other
 * colours, and most mods recoloured them) with the pattern of one of today's ores, in the mod's own colours. An ore a mod drew itself stays. Works on plain ARGB pixels, 16 by 16.
 */
final class OreShapes {
    static final int SIZE = 16, PIXELS = SIZE * SIZE;

    /** The game's ores whose patterns are handed out. */
    static final List<String> SHAPES = List.of("coal", "copper", "iron", "gold", "redstone", "lapis", "emerald", "diamond");

    /** The old pattern, a row a number, the leftmost pixel in the lowest bit (read from 1.7.10's diamond ore over its stone). */
    private static final int[] OLD = {0x0000, 0x00C0, 0x3010, 0x0180, 0x0000, 0x0C60, 0x0CF8, 0x0000, 0x0306, 0x0780, 0x0010, 0x1800, 0x3F00, 0x063C, 0x0000, 0x0000};

    /** The old lapis ore's pattern, which a few mods recoloured (read from 1.7.10's like the other). */
    private static final int[] OLD_LAPIS = {0x0000, 0x00C0, 0x303C, 0x01A0, 0x0000, 0x0C60, 0x0CF8, 0x0006, 0x0E86, 0x6F80, 0x6710, 0x601C, 0x6720, 0x0774, 0x0070, 0x0000};

    /** The old emerald ore's pattern without the grey shading around its gems. */
    private static final int[] OLD_EMERALD = {0x0020, 0x00F0, 0x00C0, 0x3020, 0x3030, 0x00F0, 0x00C0, 0x0000, 0x01C0, 0x1DE0, 0x6D00, 0xE180, 0x0380, 0x0106, 0x000E, 0x0000};

    /** The old patterns, and the game's ore whose pattern of today each turns into ({@code null}: by the kind of ore). */
    private static final int[][] PATTERNS = {OLD, OLD_LAPIS, OLD_EMERALD};
    private static final String[] NOW = {null, "lapis", "emerald"};

    /**
     * So much of an ore's cutout and an old pattern must be the same. Of 170 ore textures of old mods the recolours reach 0.71 and more, those a mod drew
     * itself (amber, gems, crystals) 0.56 and less.
     */
    private static final double ALIKE = 0.65;

    /** Every way an old pattern may lie: as it was, moved by up to a pixel, mirrored or turned (some mods did so). */
    private static final List<Laid> LAID = laid();

    private record Laid(int pattern, long[] pixels, int size) {}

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
     * An ore in one of the old patterns: its pixels (0 elsewhere) and the rock around it ({@code null}: see-through). {@code stone}: that rock is the game's
     * stone. {@code shape}: the game's ore whose pattern it takes, null when that goes by its kind.
     */
    record Ore(int[] own, int[] rock, boolean stone, String shape) {
        /** Its colours, darkest first. */
        int[] colours() {
            return java.util.Arrays.stream(own).filter(p -> p != 0).boxed().sorted(java.util.Comparator.comparingDouble(OreShapes::light)).mapToInt(Integer::intValue).toArray();
        }
    }

    /**
     * The ore of a texture, or null when it is to stay: only recolours of one of the game's old ores are redrawn. The texture is cut in two, ore and rock, at
     * every level of its colours (red, green, blue, brightness, their differences, strength, transparency); one of the cutouts is an old pattern, whatever
     * rock the ore lies in and whatever shadow the mod drew around it.
     *
     * @param hosts today's textures of the rocks an ore can lie in, stone first
     * @param rocks the plain textures of the ore's mod, asked for only when the ore lies in none of the hosts: one of them may be its rock
     */
    static Ore read(int[] pixels, List<int[]> hosts, java.util.function.Supplier<List<int[]>> rocks) {
        long[] cut = null;
        Laid pattern = null;
        double best = 0;
        double[] level = new double[PIXELS];
        for (int measure = 0; measure < MEASURES; measure++) {
            for (int i = 0; i < PIXELS; i++) level[i] = measured(pixels[i], measure);
            double[] levels = java.util.Arrays.stream(level).distinct().sorted().toArray();
            for (int l = 1; l < levels.length; l++) {
                long[] above = new long[4], below = new long[4];
                for (int i = 0; i < PIXELS; i++) (level[i] >= levels[l] ? above : below)[i >> 6] |= 1L << i;
                for (long[] half : new long[][] {above, below}) {
                    int size = size(half);
                    for (Laid laid : LAID) {
                        if (Math.min(size, laid.size) <= best * Math.max(size, laid.size)) continue;
                        int both = 0;
                        for (int k = 0; k < 4; k++) both += Long.bitCount(half[k] & laid.pixels[k]);
                        double like = (double) both / Math.max(size, laid.size);
                        if (like > best + 1e-6) {
                            best = like;
                            cut = half;
                            pattern = laid;
                        }
                    }
                }
            }
        }
        if (best < ALIKE) return null;
        boolean[] ore = new boolean[PIXELS];
        int[] own = new int[PIXELS];
        int clear = 0;
        for (int i = 0; i < PIXELS; i++) {
            ore[i] = (cut[i >> 6] >> i & 1) != 0 && pixels[i] >>> 24 >= 16;
            if (ore[i]) own[i] = pixels[i];
            if (pixels[i] >>> 24 < 16) clear++;
        }
        String shape = NOW[pattern.pattern];
        if (clear >= PIXELS / 4) return new Ore(own, null, false, shape);
        int host = nearest(pixels, hosts, PIXELS / 4);
        if (host >= 0) return new Ore(withHighlights(own, pixels, pattern.pixels, hosts.get(host)), hosts.get(host), host == 0, shape);
        List<int[]> plain = rocks.get();
        int rock = nearest(pixels, plain, PIXELS * 7 / 10); // fewer in common: a texture that only shows some of the same rock
        if (rock < 0) return new Ore(own, filled(pixels, ore), false, shape);
        return new Ore(withHighlights(own, pixels, pattern.pixels, plain.get(rock)), plain.get(rock), false, shape);
    }

    /** The ore with what else lies in the pattern and has no colour of the rock: one cut through the colours can miss a gem's glint. */
    private static int[] withHighlights(int[] own, int[] pixels, long[] pattern, int[] rock) {
        for (int i = 0; i < PIXELS; i++) {
            if (own[i] != 0 || (pattern[i >> 6] >> i & 1) == 0) continue;
            int near = Integer.MAX_VALUE;
            for (int p : rock) near = Math.min(near, apart(pixels[i], p));
            if (near > SHADE) own[i] = pixels[i];
        }
        return own;
    }

    /** So far (in red, green and blue together) from every colour of the rock is a pixel still its shade. */
    private static final int SHADE = 24;

    private static int apart(int a, int b) {
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255));
    }

    private static final int MEASURES = 9;

    private static double measured(int argb, int measure) {
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255, a = argb >>> 24;
        if (measure == 8) return a < 16 ? 0 : 1;
        if (a < 16) return -999;
        return switch (measure) {
            case 0 -> r;
            case 1 -> g;
            case 2 -> b;
            case 3 -> light(argb);
            case 4 -> r - g;
            case 5 -> g - b;
            case 6 -> r - b;
            default -> java.awt.Color.RGBtoHSB(r, g, b, null)[1];
        };
    }

    private static List<Laid> laid() {
        List<Laid> out = new ArrayList<>();
        for (int turn = 0; turn < 8; turn++) {
            for (int p = 0; p < PATTERNS.length; p++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        long[] pixels = new long[4];
                        for (int i = 0; i < PIXELS; i++) {
                            if ((PATTERNS[p][i / SIZE] >> i % SIZE & 1) == 0) continue;
                            int x = (turn & 4) != 0 ? i / SIZE : i % SIZE, y = (turn & 4) != 0 ? i % SIZE : i / SIZE;
                            x = ((turn & 1) != 0 ? SIZE - 1 - x : x) + dx;
                            y = ((turn & 2) != 0 ? SIZE - 1 - y : y) + dy;
                            if (x >= 0 && x < SIZE && y >= 0 && y < SIZE) pixels[(y * SIZE + x) >> 6] |= 1L << (y * SIZE + x);
                        }
                        out.add(new Laid(p, pixels, size(pixels)));
                    }
                }
            }
        }
        return out;
    }

    private static int size(long[] pixels) {
        int n = 0;
        for (long p : pixels) n += Long.bitCount(p);
        return n;
    }

    /** The texture with the most pixels in common, or -1 when that is fewer than {@code least}. */
    private static int nearest(int[] pixels, List<int[]> textures, int least) {
        int found = -1, most = least - 1;
        for (int t = 0; t < textures.size(); t++) {
            int same = 0;
            for (int i = 0; i < PIXELS; i++) if (same(pixels[i], textures.get(t)[i])) same++;
            if (same > most) {
                most = same;
                found = t;
            }
        }
        return found;
    }

    /** An ore of several colours at once (a rainbow): sorted by brightness they would be a jumble, so each keeps its place. */
    private static boolean manyColoured(int[] colours) {
        int[] sixths = new int[6];
        int strong = 0;
        for (int p : colours) {
            float[] hsb = java.awt.Color.RGBtoHSB(p >> 16 & 255, p >> 8 & 255, p & 255, null);
            if (hsb[1] < 0.25F) continue;
            strong++;
            sixths[(int) (hsb[0] * 6) % 6]++;
        }
        int most = 0;
        for (int i = 0; i < 6; i++) most = Math.max(most, sixths[i] + sixths[(i + 1) % 6]);
        return strong >= colours.length / 2 && most < strong * 0.7;
    }

    /** The colour of the ore's pixel nearest to a place. */
    private static int near(int[] own, int at) {
        int found = 0, least = Integer.MAX_VALUE;
        for (int i = 0; i < PIXELS; i++) {
            int dx = i % SIZE - at % SIZE, dy = i / SIZE - at / SIZE, d = dx * dx + dy * dy;
            if (own[i] != 0 && d < least) {
                least = d;
                found = own[i];
            }
        }
        return found;
    }

    /** The rock without its ore: each ore pixel takes the rock pixel half a picture away (or the next one that is rock). */
    private static int[] filled(int[] pixels, boolean[] own) {
        int[] out = pixels.clone();
        for (int i = 0; i < PIXELS; i++) {
            if (!own[i]) continue;
            for (int step = 0; step < PIXELS; step++) {
                int from = (i + PIXELS / 2 + SIZE / 2 + step * 37) % PIXELS;
                if (!own[from]) {
                    out[i] = pixels[from];
                    break;
                }
            }
        }
        return out;
    }

    private static boolean same(int a, int b) {
        return a >>> 24 >= 240 && ((a ^ b) & 0xFFFFFF) == 0;
    }

    /** The ore in another pattern. */
    static int[] draw(Ore ore, Shape shape) {
        int[] out = ore.rock == null ? new int[PIXELS] : (ore.stone ? shape.texture : ore.rock).clone();
        int[] colours = ore.colours();
        boolean many = manyColoured(colours);
        for (int k = 0; k < shape.pixels.length; k++) {
            int at = shape.pixels[k];
            out[at] = many ? near(ore.own, at) : colours[(int) Math.round(shape.rank[k] * (colours.length - 1))];
        }
        return out;
    }

    /** Words of a texture's name that do not say which ore it is. */
    private static final Set<String> NOT_THE_KIND = Set.of("ore", "ores", "block", "blocks", "deepslate", "nether", "netherrack", "end", "stone", "overlay", "tile", "vanilla", "side", "top",
            "poor", "rich", "dense", "legacy", "world", "underground", "overworld");

    /** Words of the pictures that lie beside the ores in a mod's ore folder: the rock under an ore, a geode's shell, a storage block. */
    private static final Set<String> NO_ORE_ITSELF = Set.of("underlay", "geode", "geodestone", "block", "blocks", "slag");

    /** Words that end in "ore" without being ores. */
    private static final Set<String> NOT_ORE = Set.of("core", "more", "store", "score", "before", "ignore", "restore", "explore", "shore", "chore", "bore", "snore", "pore", "spore",
            "fore", "adore", "galore", "lore", "sore", "wore", "tore", "yore");

    /** Whether a texture path names an ore, in a folder's name too ({@code ore/copper}). */
    static boolean isOre(String path) {
        boolean ore = false;
        for (String w : words(path)) {
            if (NO_ORE_ITSELF.contains(w)) return false;
            ore |= w.equals("ore") || w.equals("ores") || endsInOre(w);
        }
        return ore;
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
