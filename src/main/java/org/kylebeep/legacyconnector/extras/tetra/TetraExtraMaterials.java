/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/tetra/TetraExtraMaterials, adapted to the public
 * addon API (no core classes; the fork's per-mod "own materials" namespaces of the core's ore dictionary bridge are left out).
 */
package org.kylebeep.legacyconnector.extras.tetra;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import org.kylebeep.legacyconnector.extras.catalog.MetalCatalog;
import org.kylebeep.legacyconnector.extras.catalog.MetalCatalog.Metal;

/**
 * Tetra materials for other mods' hides, scales, fibres, fabrics, bones, rods and woods (the materials of Tetra's handles, bindings, straps, grips
 * and bone heads), and for gems, stones and metals whose item is not named {@code x_gem}/{@code x_ingot}. Only the hand-reviewed items of
 * {@code tetra-extra-materials.tsv} become materials (guessing by item name took tool parts made of bone and tools named rods). Their stats are
 * Tetra's own leather, turtle scute, string, wool, bone, blaze rod and oak, scaled by the listed tier (how much goes into making it) or the
 * item's rarity, whichever is higher; a row of {@code tetra-material-stats.tsv} replaces them.
 */
final class TetraExtraMaterials {
    private TetraExtraMaterials() {}

    static final String TABLE = "/extras/tetra-extra-materials.tsv";

    /** One category's base material (Tetra's own of that category). */
    record Template(String category, float primary, float secondary, float tertiary, int durability, int integrityGain,
                    int magic, String toolLevel, float efficiency, String requiredTool, String requiredLevel, String[] textures, String source) {}

    /** The categories, with Tetra's own material of each as the base. */
    static final Map<String, Template> TEMPLATES = new LinkedHashMap<>();

    static {
        add(new Template("scale", 3.8F, 1.5F, 3.0F, 220, 4, 88, null, 0.0F, "cut", "gold", new String[] {"scale", "skin", "crude", "default"}, "like Tetra's turtle scute"));
        add(new Template("skin", 3.0F, 2.0F, 4.5F, 198, 4, 90, null, 0.0F, "cut", "gold", new String[] {"skin", "crude", "default"}, "like Tetra's leather"));
        add(new Template("fibre", 1.0F, 0.8F, 3.0F, 200, 3, 90, null, 0.0F, "cut", "wood", new String[] {"crude", "default"}, "like Tetra's string"));
        // woven cloth (silk): Tetra's own fabric is wool (folder fabric/, category fabric)
        add(new Template("fabric", 1.0F, 1.0F, 5.0F, 200, 4, 90, null, 0.0F, "cut", "wood", new String[] {"crude", "default"}, "like Tetra's wool"));
        // horns, teeth and tusks are bone materials: Tetra's bone (stone level, mines)
        add(new Template("bone", 5.0F, 1.9F, 4.5F, 120, 5, 108, "stone", 4.5F, "hammer_dig", "wood", new String[] {"bone", "crude"}, "like Tetra's bone"));
        // rods (handles): between Tetra's stick and blaze rod
        add(new Template("rod", 3.5F, 0.5F, 3.0F, 111, 5, 100, null, 0.0F, "hammer_dig", "wood", new String[] {"crude", "default"}, "like Tetra's blaze rod"));
        // planks: Tetra's oak (its own woods are one material per plank, the tag minecraft:planks falls back to oak)
        add(new Template("wood", 3.0F, 1.7F, 6.0F, 59, 4, 90, "wood", 2.0F, "axe_dig", "wood", new String[] {"crude", "wooden"}, "like Tetra's oak"));
    }

    /** The folder a category's materials go in: cloth (silk) goes in a fabric subfolder of its own ({@link TetraFabricModules}). */
    static String folder(String category) {
        return category.equals("fabric") ? TetraFabricModules.FOLDER : category;
    }

    private static void add(Template t) {
        TEMPLATES.put(t.category, t);
    }

    /** One row of the table: item id(s), category, tier (method rank + source difficulty, 0 .. 4). */
    record Listed(ResourceLocation item, List<ResourceLocation> also, String category, int tier) {}

    static List<Listed> listed() {
        try (InputStream in = TetraExtraMaterials.class.getResourceAsStream(TABLE)) {
            if (in == null) return List.of();
            List<Listed> out = new ArrayList<>();
            for (ExtraTable.Row r : ExtraTable.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8))) {
                List<ResourceLocation> ids = new ArrayList<>();
                for (String id : r.ids()) {
                    ResourceLocation rl = ResourceLocation.tryParse(id);
                    if (rl != null) ids.add(rl);
                }
                if (!ids.isEmpty()) out.add(new Listed(ids.get(0), List.copyOf(ids.subList(1, ids.size())), r.category(), r.tier()));
            }
            return out;
        } catch (java.io.IOException | RuntimeException e) {
            return List.of();
        }
    }

    /** The listed materials that are in the game, keyed by item name (one material per row); items and keys already used are skipped. */
    static List<TetraMaterialsFeature.Entry> collect(Set<String> existingItems, Set<String> taken) {
        Map<String, Metal> found = new TreeMap<>();
        Map<String, String> categories = new TreeMap<>();
        for (Listed listed : listed()) {
            // the first of the row's items that is in the game (and not taken by another material) stands for the material
            List<ResourceLocation> present = new ArrayList<>();
            for (ResourceLocation r : Stream.concat(Stream.of(listed.item()), listed.also().stream()).toList()) {
                if (BuiltInRegistries.ITEM.containsKey(r) && !existingItems.contains(r.toString())) present.add(r);
            }
            if (present.isEmpty()) continue;
            ResourceLocation first = present.get(0);
            Item item = BuiltInRegistries.ITEM.get(first);
            Template t = TEMPLATES.get(listed.category());
            ItemStack stack;
            try {
                stack = new ItemStack(item);
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            String path = ExtraTable.key(first.getPath().toLowerCase(Locale.ROOT), listed.category());
            String name = taken.contains(path) || found.containsKey(path) ? first.getNamespace() + "_" + path : path;
            if (taken.contains(name) || found.containsKey(name)) continue;
            Metal m = MetalCatalog.Metal.of(name, listed.category().equals("gem"));
            found.put(name, m);
            for (ResourceLocation r : present) m.items.add(BuiltInRegistries.ITEM.get(r));
            categories.put(name, listed.category());
            int bonus = Math.max(listed.tier(), rarityBonus(stack));
            if (t == null) {
                // a plain gem, stone or metal: written like a catalog metal; the tuned row replaces these values
                String level = bonus <= 1 ? "stone" : bonus == 2 ? "iron" : bonus == 3 ? "diamond" : "netherite";
                m.stats = new MetalCatalog.Stats(bonus <= 1 ? 131 : bonus == 2 ? 250 : bonus == 3 ? 1561 : 2031, 4.0F + bonus, bonus, 12, level,
                        "listed " + listed.category() + (bonus > 0 ? ", tier " + bonus : ""));
                continue;
            }
            // the harvest level here only carries the tier (0 plain .. 4 end of a long chain) to material()
            String step = bonus == 0 ? "wood" : bonus == 1 ? "stone" : bonus == 2 ? "iron" : bonus == 3 ? "diamond" : "netherite";
            m.stats = new MetalCatalog.Stats(Math.round(t.durability * factor(bonus)), 0.0F, 0.0F, 15, step, t.source + (bonus > 0 ? ", tier " + bonus : ""));
        }
        List<TetraMaterialsFeature.Entry> out = new ArrayList<>();
        for (Metal m : found.values()) out.add(new TetraMaterialsFeature.Entry(m, categories.get(m.name)));
        return out;
    }

    private static int rarityBonus(ItemStack stack) {
        Rarity r = stack.getRarity();
        return r == Rarity.EPIC ? 3 : r == Rarity.RARE ? 2 : r == Rarity.UNCOMMON ? 1 : 0;
    }

    /** Durability multiplier by tier: Tetra's phantom membrane and dragon sinew (1150) are about 5.75 times string. */
    static float factor(int bonus) {
        return switch (bonus) {
            case 1 -> 1.75F;
            case 2 -> 3.0F;
            case 3 -> 5.5F;
            case 4 -> 7.5F;
            default -> 1.0F;
        };
    }

    /** The material JSON of a templated entry (hide, scale, fibre, fabric, bone, rod, wood). */
    static JsonObject material(TetraMaterialsFeature.Entry e) {
        Metal m = e.m();
        Template t = TEMPLATES.get(e.category());
        int bonus = m.stats.harvestLevel();
        JsonObject o = new JsonObject();
        o.addProperty("key", m.name);
        // Tetra keeps its own rods (stick, blaze rod, end rod) in the rod/ folder with category misc ("Rod (Misc)")
        o.addProperty("category", t.category.equals("rod") ? "misc" : t.category);
        o.addProperty("primary", t.primary + 0.5F * bonus);
        o.addProperty("secondary", t.secondary + 0.2F * bonus);
        o.addProperty("tertiary", t.tertiary + 0.5F * bonus);
        o.addProperty("durability", m.stats.uses());
        o.addProperty("integrityCost", bonus >= 4 ? 3 : bonus >= 2 ? 2 : 1);
        o.addProperty("integrityGain", t.integrityGain + bonus);
        o.addProperty("magicCapacity", t.magic - 2 * bonus);
        if (t.toolLevel == null) {
            o.addProperty("toolLevel", 0);
            o.addProperty("toolEfficiency", 0);
        } else {
            o.addProperty("toolLevel", "minecraft:" + (bonus >= 4 ? "diamond" : bonus >= 2 ? "iron" : t.toolLevel));
            o.addProperty("toolEfficiency", t.efficiency + bonus);
        }
        JsonObject tints = new JsonObject();
        String hex = String.format(Locale.ROOT, "%06x", MetalCatalog.color(m) & 0xFFFFFF);
        tints.addProperty("glyph", hex);
        tints.addProperty("texture", hex);
        o.add("tints", tints);
        JsonArray textures = new JsonArray();
        for (String s : t.textures) textures.add(s);
        o.add("textures", textures);
        JsonObject material = new JsonObject();
        JsonArray items = new JsonArray();
        for (Item i : m.items) items.add(BuiltInRegistries.ITEM.getKey(i).toString());
        material.add("items", items);
        o.add("material", material);
        JsonObject required = new JsonObject();
        required.addProperty(t.requiredTool, "minecraft:" + (bonus >= 4 ? "diamond" : bonus >= 2 ? "iron" : t.requiredLevel));
        o.add("requiredTools", required);
        return o;
    }
}
