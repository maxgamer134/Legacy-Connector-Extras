package org.kylepitcock.legacyconnector.extras.tetra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Keeps the three hand-written Tetra tables consistent: every row of the extra materials table parses, plain gems/stones/metals have a tuned row,
 * rows keyed by item id belong to a listed item with the same category, and every part name belongs to a material.
 */
class TetraTablesTest {
    private static final Path DIR = Path.of("src/main/resources/extras");

    private static List<String[]> rows(String file) throws IOException {
        List<String[]> out = new ArrayList<>();
        for (String line : Files.readAllLines(DIR.resolve(file), StandardCharsets.UTF_8)) {
            if (line.isBlank() || line.startsWith("#")) continue;
            out.add(line.split("\t", -1));
        }
        return out;
    }

    private static Map<String, String[]> stats() throws IOException {
        Map<String, String[]> out = new HashMap<>();
        for (String[] f : rows("tetra-material-stats.tsv")) {
            for (String k : f[0].split(",")) out.putIfAbsent(k.trim(), f);
        }
        return out;
    }

    @Test
    void everyExtraRowParses() throws IOException {
        List<String[]> raw = rows("tetra-extra-materials.tsv");
        String text = Files.readString(DIR.resolve("tetra-extra-materials.tsv"), StandardCharsets.UTF_8);
        List<ExtraTable.Row> parsed = ExtraTable.parse(text);
        assertEquals(raw.size(), parsed.size(), "rows of tetra-extra-materials.tsv that do not parse (category, method, source or ids)");
        assertTrue(parsed.size() > 100, "table looks empty");
    }

    @Test
    void itemIdsAreListedOnce() throws IOException {
        Set<String> seen = new HashSet<>();
        for (String[] f : rows("tetra-extra-materials.tsv")) {
            for (String id : f[0].split(",")) {
                String i = id.trim();
                assertTrue(i.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"), "bad item id " + i);
                assertTrue(seen.add(i), "item listed twice: " + i);
            }
        }
    }

    @Test
    void plainCategoriesHaveATunedRowAndCategoriesAgree() throws IOException {
        Map<String, String[]> stats = stats();
        for (String[] f : rows("tetra-extra-materials.tsv")) {
            String category = f[1].trim();
            List<String> ids = List.of(f[0].split(",")).stream().map(String::trim).toList();
            if (ExtraTable.PLAIN.contains(category)) {
                assertTrue(ids.stream().anyMatch(stats::containsKey), "a listed " + category + " needs a row in tetra-material-stats.tsv: " + ids);
            }
            for (String id : ids) {
                if (stats.containsKey(id)) assertEquals(category, stats.get(id)[1].trim(), "category of " + id + " differs between the tables");
            }
        }
    }

    @Test
    void rowsKeyedByItemIdBelongToAListedItem() throws IOException {
        Set<String> listed = new HashSet<>();
        for (String[] f : rows("tetra-extra-materials.tsv")) for (String id : f[0].split(",")) listed.add(id.trim());
        for (String key : stats().keySet()) {
            if (key.contains(":")) assertTrue(listed.contains(key), "tetra-material-stats.tsv row " + key + " names no item of tetra-extra-materials.tsv");
        }
    }

    @Test
    void partNamesBelongToAMaterial() throws IOException {
        Map<String, String[]> stats = stats();
        Set<String> listed = new HashSet<>();
        for (String[] f : rows("tetra-extra-materials.tsv")) for (String id : f[0].split(",")) listed.add(id.trim());
        String text = Files.readString(DIR.resolve("tetra-variant-names.tsv"), StandardCharsets.UTF_8);
        Map<String, List<String[]>> names = TetraVariantNames.parse(text);
        assertFalse(names.isEmpty());
        for (String key : names.keySet()) {
            assertTrue(stats.containsKey(key) || listed.contains(key), "tetra-variant-names.tsv key " + key + " is no material");
        }
    }

    @Test
    void clothIsAddedWhereStringIs() {
        JsonElement module = JsonParser.parseString("{\"variants\":[{\"materials\":[\"tetra:fibre/\"]},{\"materials\":[\"tetra:metal/\"]}]}");
        assertTrue(TetraFabricModules.addCloth(module));
        assertTrue(module.toString().contains("tetra:fabric/cloth/"));
        assertFalse(TetraFabricModules.addCloth(module), "added twice");
    }

    @Test
    void keysDropFormWords() {
        assertEquals("ruby", ExtraTable.key("item.ruby_gem", "gem"));
        assertEquals("dark_oak", ExtraTable.key("dark_oak_planks", "wood"));
        assertEquals("blizz_rod", ExtraTable.key("blizz_rod", "rod"));
    }

    @Test
    void olderModelTypeReadsAsTheCurrentOne() {
        JsonElement old = JsonParser.parseString("{\"type\":\"static\",\"location\":\"tetra:items/module/x\"}");
        JsonElement now = TetraModelTypesFeature.asCurrent(old);
        assertEquals("tetra:grid_texture", now.getAsJsonObject().get("type").getAsString());
        assertEquals("tetra:items/module/x", now.getAsJsonObject().get("location").getAsString());
        assertEquals("static", old.getAsJsonObject().get("type").getAsString(), "the input is left as it is");
    }

    /** Two spellings of one metal in one row are one material, named by the first. */
    @Test
    void spellingsOfOneRowShareAKey() {
        assertEquals("aluminum", TetraStatsTable.firstKey("aluminium"));
        assertEquals("aluminum", TetraStatsTable.firstKey("aluminum"));
        assertEquals("no_such_metal", TetraStatsTable.firstKey("no_such_metal"));
    }

    /** A gem's socket follows the tier of its finished material. */
    @Test
    void socketsFollowTheTunedTier() {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("toolLevel", "minecraft:diamond");
        assertTrue(TetraTuning.highTier(o));
        o.addProperty("toolLevel", "minecraft:iron");
        assertFalse(TetraTuning.highTier(o));
        o.addProperty("toolLevel", 0);
        assertFalse(TetraTuning.highTier(o));
    }
}
