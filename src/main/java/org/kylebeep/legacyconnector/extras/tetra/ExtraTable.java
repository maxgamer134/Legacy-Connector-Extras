/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): the table parsing and key naming of compat/tetra/TetraExtraMaterials.
 */
package org.kylebeep.legacyconnector.extras.tetra;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The text of {@code tetra-extra-materials.tsv}, without game classes (so the table tests run without Minecraft). */
final class ExtraTable {
    private ExtraTable() {}

    /** Categories with a template of Tetra's own material ({@code TetraExtraMaterials.TEMPLATES}). */
    static final Set<String> TEMPLATED = Set.of("scale", "skin", "fibre", "fabric", "bone", "rod", "wood");

    /**
     * Categories a listed item may also have without a template: a gem, stone or metal whose item is not named {@code x_gem}/{@code x_ingot}
     * (Undergarden's utherium crystal, a shard, LOTR's item.ruby). They are written like the catalog's metals and need a tuned row.
     */
    static final Set<String> PLAIN = Set.of("metal", "gem", "stone");

    /** Methods of the method column and their tier bonus. */
    static final Map<String, Integer> METHODS = Map.of("drop", 0, "craft", 0, "machine", 1, "ritual", 2);

    /** One row: item ids (the first present one names the material), category, tier (method rank + source difficulty, 0 .. 4). */
    record Row(List<String> ids, String category, int tier) {}

    /** Parses the table; rows that do not parse are left out (the table test counts them). */
    static List<Row> parse(String text) {
        List<Row> out = new ArrayList<>();
        for (String line : text.split("\\R")) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] f = line.split("\t");
            if (f.length < 4) continue;
            List<String> ids = new ArrayList<>();
            for (String s : f[0].split(",")) {
                String id = s.trim();
                if (id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) ids.add(id);
            }
            String category = f[1].trim();
            Integer method = METHODS.get(f[2].trim());
            if (ids.isEmpty() || method == null || !TEMPLATED.contains(category) && !PLAIN.contains(category)) continue;
            int source;
            try {
                source = Integer.parseInt(f[3].trim());
            } catch (NumberFormatException e) {
                continue;
            }
            out.add(new Row(List.copyOf(ids), category, Math.max(0, Math.min(4, method + source))));
        }
        return out;
    }

    /**
     * The material key of a listed item: its path, cleaned of the form words for the categories named the way Tetra names its own (oak,
     * amethyst, cobblestone): legacy {@code item.}/{@code tile.} prefixes, {@code _planks}, {@code _crystal}, {@code _shard}, {@code _gem}, {@code _ingot}.
     * The older categories keep the plain path unless it is a legacy {@code item.x} id.
     */
    static String key(String path, String category) {
        String k = path.replaceFirst("^(item|tile)\\.", "");
        if (category.equals("wood")) k = k.replaceAll("(_wood)?_?planks?$", "").replaceAll("^planks?_?", "");
        if (category.equals("gem")) k = k.replaceAll("_(crystal|shard|gem|chunk)$", "").replaceAll("^gem_", "");
        if (category.equals("metal")) k = k.replaceAll("_?ingot$", "").replaceAll("^ingot_?", "");
        if (!category.equals("wood") && !PLAIN.contains(category) && k.equals(path)) return path;
        k = k.replaceAll("[^a-z0-9_]", "_").replaceAll("_+", "_").replaceAll("^_|_$", "");
        return k.isEmpty() ? path.replaceAll("[^a-z0-9_]", "_") : k;
    }
}
