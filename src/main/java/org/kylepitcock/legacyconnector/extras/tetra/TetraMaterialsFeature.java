package org.kylepitcock.legacyconnector.extras.tetra;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.kylepitcock.legacyconnector.extras.ExtrasFeature;
import org.kylepitcock.legacyconnector.extras.catalog.MetalCatalog;
import org.kylepitcock.legacyconnector.extras.catalog.MetalCatalog.Metal;

/**
 * Tetra materials for other mods' metals and gems. Tetra builds modular tools from data-driven materials and ships them for the vanilla metals
 * and gems only. Every other mod's {@code x_ingot} / {@code x_gem} item becomes a Tetra material the way a Tetra add-on data pack adds one: one
 * material per metal name, stats from the metal's own tool tier (else Tetra's copper or a mid gem), hand-tuned where {@code tetra-material-stats.tsv}
 * has a row (method: docs/Tetra-Material-Tuning.md), tinted with the item texture's average colour. Metals Tetra or its add-ons already have are left alone.
 * The data pack itself is written by {@link TetraPack}, shared with {@link TetraExtraMaterialsFeature}.
 *
 * <p>Carried over from maxgamer134's Legacy Connector fork (MIT): {@code TetraMaterials}, adapted to the public addon API and a native data pack
 * ({@code AddPackFindersEvent}). With Legacy Connector's API 0.4 it also takes the legacy ore dictionary's ingots and gems, legacy tool materials and
 * Tinkers' Construct 1.7.10's materials ({@code MetalCatalog}, {@code LegacyMetals}).
 */
public final class TetraMaterialsFeature implements ExtrasFeature {
    static final String KEY = "tetra_materials";
    private static final List<String> LEVELS = List.of("wood", "gold", "stone", "iron", "diamond", "netherite");
    private static final Pattern STONE = Pattern.compile(".*(stone|rock|rack|flint|obsidian|basalt|granite|diorite|andesite|marble|slate|basanite|limestone).*");

    /** A generated material: the metal (or hide, rod, wood...) and the Tetra category it goes in (metal, gem, stone, skin, ...). */
    record Entry(Metal m, String category) {}

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String description() {
        return "Tetra materials for other mods' metals and gems (x_ingot, x_gem items), with hand-tuned stats.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("tetra");
    }

    @Override
    public void addPacks(AddPackFindersEvent event) {
        TetraPack.addPacks(event);
    }

    /** The metals and gems of the pack that get a material (Tetra's existing ones left out). */
    static List<Entry> collect(TetraPack.Existing existing) {
        List<Entry> out = new ArrayList<>();
        Map<String, Entry> byRow = new HashMap<>();
        // with Legacy Connector's API 0.4 also the legacy ore dictionary's ingots and gems and Tinkers' Construct 1.7.10's materials
        for (Metal m : MetalCatalog.collect(true).values()) {
            if (existing.keys().contains(m.name)) continue;
            String tuned = TetraStatsTable.category(m.name);
            boolean hasRow = tuned != null && !m.kind.equals("other") && (tuned.equals("metal") || tuned.equals("gem") || tuned.equals("stone"));
            // the tool-worthy ones, every Tinkers material whatever its durability (its own mod made it for tools), and hand-tuned ones
            boolean tinkers = m.stats != null && m.stats.source().startsWith("Tinkers material");
            if (!MetalCatalog.toolWorthy(m) && !tinkers && !hasRow) continue;
            // stone for rocks (by name, whatever their item is), else metal or gem; other non-metals (Tinkers' wood, slime, paper) get none
            String category = STONE.matcher(m.name).matches() ? "stone" : m.kind.equals("other") ? null : m.gem ? "gem" : "metal";
            if (category == null) continue;
            if (tuned != null && (tuned.equals("metal") || tuned.equals("gem") || tuned.equals("stone"))) category = tuned; // the hand-reviewed category wins
            m.items.removeIf(i -> existing.items().contains(BuiltInRegistries.ITEM.getKey(i).toString()));
            if (m.items.isEmpty()) continue;
            Entry entry = new Entry(m, category);
            // one metal spelled two ways in one row (aluminum, aluminium) is one material holding the items of both
            Entry same = tuned == null ? null : byRow.putIfAbsent(TetraStatsTable.firstKey(m.name), entry);
            if (same != null) same.m().items.addAll(m.items);
            else out.add(entry);
        }
        return out;
    }

    /** The material JSON of a metal, gem or stone (also of a hand-listed gem, stone or metal of {@code tetra-extra-materials.tsv}). */
    static JsonObject material(Entry e, boolean ownTraits) {
        Metal m = e.m();
        String category = e.category();
        boolean stone = category.equals("stone");
        MetalCatalog.Stats s = m.stats;
        int rank = LEVELS.indexOf(s.level());
        JsonObject o = new JsonObject();
        o.addProperty("key", m.name);
        o.addProperty("category", category);
        o.addProperty("primary", round(clamp(s.damage() + 3.0F, 1.0F, 15.0F)));
        o.addProperty("secondary", stone ? 3.0F + 0.6F * Math.max(0, rank - 2) : m.gem ? 2.9F : 3.8F);
        o.addProperty("tertiary", m.gem || stone ? 0.0F : 3.0F);
        o.addProperty("durability", Math.max(1, s.uses()));
        o.addProperty("integrityCost", rank <= 2 ? 1 : 2);
        o.addProperty("integrityGain", m.gem ? 2 : stone ? 4 : 5);
        o.addProperty("magicCapacity", Math.max(20, Math.min(150, s.enchantability() * 6)));
        o.addProperty("toolLevel", "minecraft:" + s.level());
        o.addProperty("toolEfficiency", round(clamp(s.speed(), 1.0F, 30.0F)));
        TetraTuning.apply(m.name, s, category, ownTraits, m.traits, o);
        JsonObject tints = new JsonObject();
        String hex = String.format(Locale.ROOT, "%06x", MetalCatalog.color(m) & 0xFFFFFF);
        tints.addProperty("glyph", hex);
        tints.addProperty("texture", hex);
        o.add("tints", tints);
        JsonObject material = new JsonObject();
        JsonArray items = new JsonArray();
        for (Item i : m.items) items.add(BuiltInRegistries.ITEM.getKey(i).toString());
        material.add("items", items);
        o.add("material", material);
        JsonObject required = new JsonObject();
        required.addProperty("hammer_dig", "minecraft:" + (rank <= 2 ? "wood" : rank == 3 ? "gold" : rank == 4 ? "stone" : "iron"));
        o.add("requiredTools", required);
        return o;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static float round(float v) {
        return Math.round(v * 10.0F) / 10.0F;
    }

    /** "Crimson Stained Cloth" -> "Crimson stained cloth" (Tetra's names are sentence case). */
    static String sentence(String title) {
        return title.isEmpty() ? title : title.charAt(0) + title.substring(1).toLowerCase(Locale.ROOT);
    }
}
