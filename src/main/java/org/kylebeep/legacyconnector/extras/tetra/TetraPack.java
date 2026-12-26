/*
 * The pack writing of maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/tetra/TetraMaterials.contribute, as a native
 * data pack and resource pack of Extras.
 */
package org.kylebeep.legacyconnector.extras.tetra;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.kylebeep.legacyconnector.extras.Features;
import org.kylebeep.legacyconnector.extras.catalog.MetalCatalog;
import org.kylebeep.legacyconnector.extras.pack.MemoryPack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The data pack and resource pack of the generated Tetra materials, shared by {@code tetra_materials} (metals and gems) and
 * {@code tetra_extra_materials} (hand-listed hides, scales, fibres, fabrics, bones, rods, woods, gems and stones). One pack holds both, so their
 * keys never clash and two materials shown under the same name are told apart. Effects of {@code tetra_traits} are written only while that
 * feature is on.
 */
public final class TetraPack {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/Tetra");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    /** Key of the Tetra traits feature (its effects go into the materials only while it is on). */
    public static final String TRAITS_KEY = "tetra_traits";

    private static volatile List<TetraMaterialsFeature.Entry> entries;

    private TetraPack() {}

    /** The material keys and items of the Tetra materials that exist (Tetra's own and its add-ons' data in mod jars). */
    record Existing(Set<String> keys, Set<String> items) {}

    /** Offers the pack of the given type once, whichever of the two material features asks first. */
    static synchronized void addPacks(AddPackFindersEvent event) {
        PackType type = event.getPackType();
        if (type != PackType.SERVER_DATA && type != PackType.CLIENT_RESOURCES) return;
        // the metals feature writes the pack; the extra materials feature only when the metals feature is off
        List<TetraMaterialsFeature.Entry> all = entries();
        if (all.isEmpty()) return;
        boolean traits = Features.active(TRAITS_KEY);
        MemoryPack pack = new MemoryPack("legacyconnector_extras_tetra_" + (type == PackType.SERVER_DATA ? "data" : "lang"),
                "Legacy Connector Extras: Tetra materials", type);
        if (type == PackType.SERVER_DATA) writeData(pack, all, traits);
        else writeLang(pack, all, traits);
        event.addRepositorySource(consumer -> consumer.accept(pack.toPack()));
    }

    /** The generated materials (computed once: the registries are complete when the first pack is built). */
    public static synchronized List<TetraMaterialsFeature.Entry> entries() {
        if (entries == null) {
            try {
                entries = collect(Features.active(TetraMaterialsFeature.KEY), Features.active(TetraExtraMaterialsFeature.KEY));
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Could not collect the materials for Tetra", e);
                entries = List.of();
            }
        }
        return entries;
    }

    /** Material key -> the item that stands for it (its first): for features that follow the generated materials (cloaks). */
    public static Map<String, Item> materialItems() {
        Map<String, Item> out = new LinkedHashMap<>();
        for (TetraMaterialsFeature.Entry e : entries()) {
            if (!e.m().items.isEmpty()) out.put(e.m().name, e.m().items.iterator().next());
        }
        return out;
    }

    private static List<TetraMaterialsFeature.Entry> collect(boolean metals, boolean extras) {
        Existing existing = existing();
        List<TetraMaterialsFeature.Entry> out = new ArrayList<>();
        if (metals) out.addAll(TetraMaterialsFeature.collect(existing));
        if (extras) {
            Set<String> taken = new HashSet<>(existing.keys());
            Set<String> used = new HashSet<>(existing.items());
            for (TetraMaterialsFeature.Entry e : out) {
                taken.add(e.m().name);
                for (Item i : e.m().items) used.add(BuiltInRegistries.ITEM.getKey(i).toString());
            }
            out.addAll(TetraExtraMaterials.collect(used, taken));
        }
        for (TetraMaterialsFeature.Entry e : out) MetalCatalog.color(e.m());
        return List.copyOf(out);
    }

    private static void writeData(MemoryPack pack, List<TetraMaterialsFeature.Entry> all, boolean traits) {
        for (TetraMaterialsFeature.Entry e : all) {
            boolean templated = TetraExtraMaterials.TEMPLATES.containsKey(e.category());
            JsonObject o = templated ? TetraExtraMaterials.material(e) : TetraMaterialsFeature.material(e, traits);
            TetraStatsTable.apply(e, o, traits); // the hand-tuned row, when there is one
            put(pack, "data/tetra/materials/" + TetraExtraMaterials.folder(e.category()) + "/" + e.m().name + ".json", GSON.toJson(o));
            if (e.category().equals("gem")) {
                // a socket of the gem too, as Tetra has for its own gems (socket_diamond, socket_emerald)
                String hex = String.format(Locale.ROOT, "%06x", MetalCatalog.color(e.m()) & 0xFFFFFF);
                put(pack, "data/tetra/materials/socket/" + e.m().name + ".json",
                        GSON.toJson(TetraTuning.socket(o, e.m().name, hex, TetraTuning.highTier(o))));
            }
        }
        if (all.stream().anyMatch(e -> e.category().equals("fabric"))) TetraFabricModules.patch(pack);
        TetraStatsTable.report();
        LOG.info("Added {} Tetra materials for other mods' items: {}", all.size(),
                all.stream().map(e -> e.category() + "/" + e.m().name + " (" + e.m().stats.source() + ")").toList());
    }

    private static void writeLang(MemoryPack pack, List<TetraMaterialsFeature.Entry> all, boolean traits) {
        JsonObject lang = new JsonObject();
        Map<String, String> shown = new LinkedHashMap<>();
        for (TetraMaterialsFeature.Entry e : all) {
            String name = TetraMaterialsFeature.sentence(MetalCatalog.title(e.m().name));
            lang.addProperty("tetra.material." + e.m().name, name);
            lang.addProperty("tetra.material." + e.m().name + ".prefix", name);
            // named parts of the material (tetra-variant-names.tsv), as Tetra's "Blazing hilt" of the blaze rod; may rename the material
            TetraVariantNames.add(e, lang);
            shown.put(e.m().name, lang.get("tetra.material." + e.m().name).getAsString());
        }
        // two materials shown under one name (two mods' topaz, three mods' "Obsidian rod"): every one but the first (an unqualified key
        // first) is qualified with its mod's name
        Map<String, List<TetraMaterialsFeature.Entry>> byName = new TreeMap<>();
        for (TetraMaterialsFeature.Entry e : all) byName.computeIfAbsent(shown.get(e.m().name).toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(e);
        for (List<TetraMaterialsFeature.Entry> same : byName.values()) {
            if (same.size() < 2) continue;
            same.sort(Comparator.comparing((TetraMaterialsFeature.Entry e) -> qualifiedKey(e)).thenComparing(e -> e.m().name));
            for (TetraMaterialsFeature.Entry e : same.subList(1, same.size())) {
                String mod = modName(e);
                if (mod == null) continue;
                String n = shown.get(e.m().name);
                n = mod + " " + Character.toLowerCase(n.charAt(0)) + n.substring(1);
                shown.put(e.m().name, n);
                lang.addProperty("tetra.material." + e.m().name, n);
                lang.addProperty("tetra.material." + e.m().name + ".prefix", n);
            }
        }
        for (TetraMaterialsFeature.Entry e : all) {
            if (!e.category().equals("gem")) continue;
            String name = shown.get(e.m().name);
            lang.addProperty("tetra.material.socket_" + e.m().name, name);
            lang.addProperty("tetra.material.socket_" + e.m().name + ".prefix", name);
        }
        if (traits) {
            for (String[] t : OwnEffects.NAMES) {
                lang.addProperty("tetra.stats." + t[0], t[1]);
                lang.addProperty("tetra.stats." + t[0] + ".tooltip", t[2]);
                lang.addProperty("tetra.stats." + t[0] + ".tooltip_short", t[2]);
            }
            lang.addProperty(OwnEffects.ENERGY_LINE, "Energy: %s / %s FE");
        }
        put(pack, "assets/legacyconnector_extras/lang/en_us.json", GSON.toJson(lang));
    }

    private static void put(MemoryPack pack, String path, String json) {
        pack.put(path, json.getBytes(StandardCharsets.UTF_8));
    }

    /** Whether the material's key carries its mod's namespace (the second of two same-named items: {@code pastel_topaz}). */
    private static boolean qualifiedKey(TetraMaterialsFeature.Entry e) {
        for (Item i : e.m().items) {
            if (e.m().name.startsWith(BuiltInRegistries.ITEM.getKey(i).getNamespace() + "_")) return true;
        }
        return false;
    }

    /** The display name of the mod of the material's first item (null when unknown). */
    private static String modName(TetraMaterialsFeature.Entry e) {
        if (e.m().items.isEmpty()) return null;
        String ns = BuiltInRegistries.ITEM.getKey(e.m().items.iterator().next()).getNamespace();
        return ModList.get().getModContainerById(ns).map(c -> c.getModInfo().getDisplayName()).orElse(MetalCatalog.title(ns));
    }

    private static Existing existing() {
        Set<String> keys = new HashSet<>(List.of("iron", "gold", "copper", "netherite", "diamond", "emerald", "amethyst", "lapis", "quartz"));
        Set<String> items = new HashSet<>();
        for (var info : ModList.get().getModFiles()) {
            try {
                Path dir = info.getFile().findResource("data", "tetra", "materials");
                if (dir == null || !Files.isDirectory(dir)) continue;
                try (var walk = Files.walk(dir)) {
                    for (Path file : (Iterable<Path>) walk.filter(f -> f.toString().endsWith(".json"))::iterator) {
                        try {
                            JsonElement e = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                            if (!e.isJsonObject()) continue;
                            JsonObject o = e.getAsJsonObject();
                            String key = o.has("key") ? o.get("key").getAsString() : null;
                            if (key != null) keys.add(key);
                            JsonObject mat = o.has("material") && o.get("material").isJsonObject() ? o.getAsJsonObject("material") : null;
                            if (mat != null && mat.has("items") && mat.get("items").isJsonArray()) {
                                for (JsonElement i : mat.getAsJsonArray("items")) {
                                    String item = i.getAsString();
                                    items.add(item);
                                    // add-ons name materials "<mod>_<name>" (Tetranomicon: twilightforest_ironwood): the plain name is taken too
                                    ResourceLocation id = ResourceLocation.tryParse(item);
                                    if (key != null && id != null && key.startsWith(id.getNamespace() + "_") && BuiltInRegistries.ITEM.containsKey(id)) {
                                        keys.add(key.substring(id.getNamespace().length() + 1));
                                    }
                                }
                            }
                        } catch (RuntimeException | java.io.IOException ignored) {
                            // a file that does not parse is no material
                        }
                    }
                }
            } catch (RuntimeException | java.io.IOException ignored) {
                // a mod file that cannot be listed has no materials for us
            }
        }
        return new Existing(keys, items);
    }
}
