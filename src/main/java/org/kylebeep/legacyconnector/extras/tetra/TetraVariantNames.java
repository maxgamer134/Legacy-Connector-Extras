/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/tetra/TetraVariantNames.
 */
package org.kylebeep.legacyconnector.extras.tetra;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Names of the parts made of one generated material, as Tetra names its own (the blaze rod's "Blazing hilt", the phantom membrane's
 * "Twined phantom membrane"): {@code tetra.variant.<module key>/<material key>}. The hand-written list is {@code tetra-variant-names.tsv},
 * keyed like {@code tetra-material-stats.tsv} (material name or item id), so the name follows the generated key whatever it becomes in a pack.
 */
final class TetraVariantNames {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/TetraNames");
    static final String TABLE = "/extras/tetra-variant-names.tsv";
    private static volatile Map<String, List<String[]>> rows;

    private TetraVariantNames() {}

    /** Key -> rows of {module keys (comma separated), name}. */
    static Map<String, List<String[]>> parse(String text) {
        Map<String, List<String[]>> r = new HashMap<>();
        for (String line : text.split("\\R")) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] f = line.split("\t");
            if (f.length < 3) {
                LOG.warn("tetra-variant-names.tsv: a row with {} columns is left out: {}", f.length, line);
                continue;
            }
            r.computeIfAbsent(f[0].trim(), k -> new ArrayList<>()).add(new String[] {f[1].trim(), f[2].trim()});
        }
        return r;
    }

    private static Map<String, List<String[]>> rows() {
        Map<String, List<String[]>> r = rows;
        if (r != null) return r;
        try (InputStream in = TetraVariantNames.class.getResourceAsStream(TABLE)) {
            r = in == null ? Map.of() : parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            LOG.warn("tetra-variant-names.tsv could not be read: {}", e.toString());
            r = Map.of();
        }
        return rows = r;
    }

    /** Adds the named parts of the entry to the lang object. */
    static void add(TetraMaterialsFeature.Entry e, JsonObject lang) {
        String key = TetraStatsTable.rowKey(e);
        List<String[]> named = rows().get(key != null ? key : e.m().name);
        // a material of several items is named under any of their ids
        for (var i = e.m().items.iterator(); named == null && i.hasNext(); ) {
            Item item = i.next();
            named = rows().get(BuiltInRegistries.ITEM.getKey(item).toString());
        }
        if (named == null) return;
        for (String[] n : named) {
            for (String module : n[0].split(",")) {
                if (module.isBlank()) continue;
                if (module.trim().equals("material")) {
                    // the material's own name, where its item id makes a poor one (Thaumcraft 6's enchanted fabric is "fabric")
                    lang.addProperty("tetra.material." + e.m().name, n[1]);
                    lang.addProperty("tetra.material." + e.m().name + ".prefix", n[1]);
                } else {
                    lang.addProperty("tetra.variant." + module.trim() + "/" + e.m().name, n[1]);
                }
            }
        }
    }
}
