package org.kylepitcock.legacyconnector.extras.thaumcraft;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The value table {@code modern_aspects.txt} (format in its head) and Thaumcraft 4's arithmetic for recipes, on plain maps. */
final class AspectTable {
    private static final String DIR = "/legacyconnector_extras/thaumcraft/";
    private static final Map<String, List<String>> LISTS = Map.of(
            "color", List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue",
                    "brown", "green", "red", "black"),
            "coral", List.of("tube", "brain", "bubble", "fire", "horn"),
            "sherd", List.of("angler", "archer", "arms_up", "blade", "brewer", "burn", "danger", "explorer", "flow", "friend", "guster", "heart",
                    "heartbreak", "howl", "miner", "mourner", "plenty", "prize", "scrape", "sheaf", "shelter", "skull", "snort"));
    /** Thaumcraft's own limit for a value worked out from recipes ({@code capAspects(list, 64)}). */
    static final int CAP = 64;

    private AspectTable() {}

    /** Item path (Minecraft's) to aspect constant and amount. */
    static Map<String, Map<String, Integer>> values() {
        Map<String, Map<String, Integer>> out = new LinkedHashMap<>();
        for (String line : lines("modern_aspects.txt")) {
            int eq = line.indexOf('=');
            String[] pairs = line.substring(eq + 1).strip().split("\\s+");
            if (eq < 0 || pairs.length % 2 != 0) throw new IllegalStateException("modern_aspects.txt: " + line);
            Map<String, Integer> aspects = new LinkedHashMap<>();
            for (int i = 0; i < pairs.length; i += 2) aspects.put(pairs[i], Integer.parseInt(pairs[i + 1]));
            for (String item : line.substring(0, eq).strip().split("\\s+")) {
                for (String id : expand(item)) {
                    if (out.put(id, aspects) != null) throw new IllegalStateException("modern_aspects.txt lists " + id + " twice");
                }
            }
        }
        return out;
    }

    /** The registry names of 1.7.10's own blocks and items, without {@code minecraft:}. */
    static Set<String> oldNames() {
        return new LinkedHashSet<>(lines("names_1_7_10.txt"));
    }

    private static List<String> expand(String item) {
        int open = item.indexOf('{');
        if (open < 0) return List.of(item);
        int close = item.indexOf('}');
        List<String> out = new ArrayList<>();
        for (String v : LISTS.get(item.substring(open + 1, close))) out.add(item.substring(0, open) + v + item.substring(close + 1));
        return out;
    }

    private static List<String> lines(String file) {
        List<String> out = new ArrayList<>();
        try (InputStream in = AspectTable.class.getResourceAsStream(DIR + file)) {
            if (in == null) throw new IllegalStateException("missing " + DIR + file);
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line = r.readLine(); line != null; line = r.readLine()) {
                int hash = line.indexOf('#');
                String text = (hash < 0 ? line : line.substring(0, hash)).strip();
                if (!text.isEmpty()) out.add(text);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    /**
     * The aspects of one result of a recipe, as Thaumcraft 4 works them out ({@code getAspectsFromIngredients}): three quarters of the
     * ingredients' sum divided by the result count, rounded down, at most {@link #CAP}. Where that rounds everything away (three granite make
     * six slabs) one point of the strongest aspect stays. Empty when the ingredients have none.
     */
    static Map<String, Integer> perResult(Map<String, Integer> sum, int count) {
        Map<String, Integer> out = new LinkedHashMap<>();
        String strongest = null;
        for (Map.Entry<String, Integer> e : sum.entrySet()) {
            if (e.getValue() <= 0) continue;
            if (strongest == null || e.getValue() > sum.get(strongest)) strongest = e.getKey();
            int amount = (int) (e.getValue() * 0.75f / Math.max(1, count));
            if (amount > 0) out.put(e.getKey(), Math.min(CAP, amount));
        }
        return !out.isEmpty() ? out : strongest == null ? Collections.emptyMap() : Map.of(strongest, 1);
    }

    /**
     * Whether an aspect list holds an aspect, by its {@code getAspects()}. Its size does not tell: for an item Thaumcraft found nothing for,
     * {@code capAspects} leaves a list with one entry whose aspect is null, and that is what it finds in its table the next time it is asked.
     */
    static boolean any(Object[] aspects) {
        for (Object aspect : aspects) {
            if (aspect != null) return true;
        }
        return false;
    }

    /** Thaumcraft 4 takes the recipe that gives the fewest points, but some. */
    static boolean better(Map<String, Integer> candidate, Map<String, Integer> best) {
        return !candidate.isEmpty() && (best == null || total(candidate) < total(best));
    }

    private static int total(Map<String, Integer> aspects) {
        return aspects.values().stream().mapToInt(Integer::intValue).sum();
    }
}
