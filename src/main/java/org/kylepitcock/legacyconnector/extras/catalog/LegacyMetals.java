/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): the legacy parts of compat/MetalCatalog (fromOreDictionary,
 * legacyToolMaterial, fromTinkers, tinkersItems, kind, legacy icons), rewritten on Legacy Connector's addon API 0.4 (LegacyOreDictionary,
 * LegacyToolMaterials) and Tinkers' own registry by name.
 */
package org.kylepitcock.legacyconnector.extras.catalog;

import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.kylepitcock.legacyconnector.api.LegacyAccess;
import org.kylepitcock.legacyconnector.api.LegacyApi;
import org.kylepitcock.legacyconnector.api.LegacyContentHooks;
import org.kylepitcock.legacyconnector.api.LegacyItems;
import org.kylepitcock.legacyconnector.api.LegacyMod;
import org.kylepitcock.legacyconnector.api.LegacyOreDictionary;
import org.kylepitcock.legacyconnector.api.LegacyToolMaterials;
import org.kylepitcock.legacyconnector.api.LegacyVersion;
import org.kylepitcock.legacyconnector.extras.catalog.MetalCatalog.Metal;
import org.kylepitcock.legacyconnector.extras.catalog.MetalCatalog.Stats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The metals of hosted legacy mods, read through Legacy Connector's addon API 0.4: ore dictionary names {@code ingotTin} / {@code gemRuby} of the
 * 1.7.10 family and 1.12.2, their tool materials ({@code Item.ToolMaterial}, {@code EnumHelper} additions), and Tinkers' Construct 1.7.10's tool
 * materials from its own registry ({@code TConstructRegistry.toolMaterials}, {@code PatternBuilder}). Nothing here is used with an older Legacy
 * Connector ({@link #available()}).
 */
public final class LegacyMetals {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/MetalCatalog");
    /** The legacy versions with an ore dictionary and tool materials (the older ones share the 1.7.10 answers). */
    static final List<LegacyVersion> VERSIONS = List.of(LegacyVersion.V1_7_10, LegacyVersion.V1_12_2);
    private static final Set<String> VANILLA_TOOLS = Set.of("WOOD", "STONE", "IRON", "EMERALD", "DIAMOND", "GOLD");
    private static volatile Boolean available;

    private LegacyMetals() {}

    /** Whether the running Legacy Connector offers API 0.4 (the ore dictionary and tool material views). */
    public static boolean available() {
        Boolean a = available;
        if (a == null) {
            try {
                Class.forName("org.kylepitcock.legacyconnector.api.LegacyOreDictionary", false, LegacyMetals.class.getClassLoader());
                Class.forName("org.kylepitcock.legacyconnector.api.LegacyToolMaterials", false, LegacyMetals.class.getClassLoader());
                a = true;
            } catch (ClassNotFoundException | LinkageError e) {
                a = false;
            }
            available = a;
        }
        return a;
    }

    // ------------------------------------------------------------------ ore dictionary

    /** Ore dictionary names {@code ingotTin}, {@code gemRuby} of every hosted legacy mod (1.7.10 family, 1.12.2). */
    static void fromOreDictionary(Map<String, Metal> found) {
        for (LegacyVersion version : VERSIONS) {
            List<String> names;
            try {
                names = LegacyOreDictionary.names(version);
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            for (String ore : names) {
                boolean gem;
                String rest;
                if (ore.startsWith("ingot") && ore.length() > 5 && Character.isUpperCase(ore.charAt(5))) {
                    gem = false;
                    rest = ore.substring(5);
                } else if (ore.startsWith("gem") && ore.length() > 3 && Character.isUpperCase(ore.charAt(3))) {
                    gem = true;
                    rest = ore.substring(3);
                } else continue;
                Metal m = MetalCatalog.metal(found, snake(rest), gem);
                if (m == null) continue;
                try {
                    for (ItemStack stack : LegacyOreDictionary.stacks(ore, version)) {
                        if (stack.isEmpty()) continue;
                        m.items.add(stack.getItem());
                        legacyIcon(m, stack);
                    }
                } catch (RuntimeException | LinkageError e) {
                    // an entry that cannot be resolved is left out
                }
            }
        }
    }

    /** The texture a legacy item names for itself ({@code setTextureName}), read from its mod's jar when its colour is needed. */
    static void legacyIcon(Metal m, ItemStack stack) {
        Optional<ResourceLocation> icon;
        try {
            icon = LegacyOreDictionary.iconOf(stack);
        } catch (RuntimeException | LinkageError e) {
            return;
        }
        if (icon.isEmpty()) return;
        String path = "assets/" + icon.get().getNamespace() + "/textures/items/" + icon.get().getPath() + ".png";
        String owner = BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
        m.legacyIcons.add(() -> {
            byte[] own = readFrom(owner, path);
            return own != null ? own : MetalCatalog.read(path);
        });
    }

    /** An asset of a hosted legacy mod: {@code assets/<namespace>/...} from the jar of the mod of that id (or any legacy mod's jar). */
    static byte[] readLegacy(String path) {
        if (!path.startsWith("assets/")) return null;
        int slash = path.indexOf('/', 7);
        if (slash < 0) return null;
        return readFrom(path.substring(7, slash), path);
    }

    private static byte[] readFrom(String modId, String path) {
        try {
            Optional<LegacyMod> mod = LegacyApi.mod(modId);
            if (mod.isEmpty()) return null;
            ClassLoader loader = mod.get().classLoader();
            if (loader == null) return null;
            try (InputStream in = loader.getResourceAsStream(path)) {
                if (in != null) return in.readAllBytes();
            }
            // 1.7.10 mods name their domain in any case ("IC2"); jars hold it in lower case
            String lower = "assets/" + path.substring(7).toLowerCase(Locale.ROOT);
            try (InputStream in = loader.getResourceAsStream(lower)) {
                return in == null ? null : in.readAllBytes();
            }
        } catch (java.io.IOException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** "ingot" or "gem" by the items' ore dictionary names (else their ids), "other" when neither. */
    static String kind(Metal m) {
        boolean ingot = false, gem = false;
        for (Item item : m.items) {
            try {
                for (String name : LegacyOreDictionary.namesOf(new ItemStack(item))) {
                    ingot |= name.startsWith("ingot");
                    gem |= name.startsWith("gem");
                }
            } catch (RuntimeException | LinkageError ignored) {
                // not a legacy item
            }
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            ingot |= path.contains("ingot");
            gem |= path.contains("gem");
        }
        return ingot ? "ingot" : gem ? "gem" : "other";
    }

    // ------------------------------------------------------------------ tool materials

    /**
     * A legacy tool material repaired with one of the metal's items, or named after the metal ({@code TIN}, {@code MOD_TIN}). A repair item
     * with subtypes (Botania's mana resources) names no metal by itself, since a tool material holds only the item: those match by name.
     * Only a metal with an item of a legacy mod matches by name: a native mod's metal may merely end alike.
     */
    static Stats toolMaterial(Metal m) {
        String letters = m.name.replace("_", "");
        boolean legacyItem = m.items.stream().anyMatch(i -> LegacyApi.versionOfNamespace(BuiltInRegistries.ITEM.getKey(i).getNamespace()).isPresent());
        LegacyToolMaterials.Material byName = null;
        for (LegacyVersion version : VERSIONS) {
            List<LegacyToolMaterials.Material> all;
            try {
                all = LegacyToolMaterials.of(version);
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            for (LegacyToolMaterials.Material tm : all) {
                if (VANILLA_TOOLS.contains(tm.name())) continue;
                ItemStack repair = tm.repairItem();
                if (repair != null && !repair.isEmpty() && m.items.contains(repair.getItem()) && !hasSubtypes(repair, version)) {
                    return stats(tm, "legacy tool material " + tm.name());
                }
                String n = tm.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
                if (byName == null && legacyItem && (n.equals(letters) || (n.endsWith(letters) && n.length() - letters.length() <= 16))) byName = tm;
            }
        }
        return byName == null ? null : stats(byName, "legacy tool material " + byName.name());
    }

    private static boolean hasSubtypes(ItemStack stack, LegacyVersion version) {
        try {
            Object item = LegacyContentHooks.itemKey(stack, version).map(LegacyContentHooks.LegacyItemKey::legacyItem).orElse(null);
            return item != null && Boolean.TRUE.equals(LegacyAccess.invoke(item, "getHasSubtypes"));
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    static Stats stats(LegacyToolMaterials.Material tm, String source) {
        String level = MetalCatalog.level(tm.harvestLevel());
        return new Stats(MetalCatalog.uses(tm.uses(), level), tm.efficiency(), tm.damage(), tm.enchantability(), level,
                source + MetalCatalog.unbreakableNote(tm.uses()));
    }

    // ------------------------------------------------------------------ Tinkers' Construct 1.7.10

    /** Tinkers' Construct 1.7.10's registry class, by name through its legacy mod; null when it is not hosted. */
    public static Class<?> tinkers(String className) {
        try {
            return LegacyApi.classOf("TConstruct", className).orElse(null);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /**
     * Tinkers' Construct 1.7.10 tool materials (its own and every add-on's), read from {@code TConstructRegistry.toolMaterials} with their Tinkers
     * stats and colour; their items are the ones {@code PatternBuilder} turns into parts of that material. They come first: an ingot of the same
     * name only adds its items.
     */
    static void fromTinkers(Map<String, Metal> found) {
        Class<?> registry = tinkers("tconstruct.library.TConstructRegistry");
        if (registry == null) return;
        try {
            Map<?, ?> tools = (Map<?, ?>) LegacyAccess.getStatic(registry, "toolMaterials");
            Map<Integer, Set<Item>> items = tinkersItems();
            int added = 0;
            for (Map.Entry<?, ?> e : tools.entrySet()) {
                Object tm = e.getValue();
                String name = snake(String.valueOf(LegacyAccess.getField(tm, "materialName"))).replaceAll("[^a-z0-9_]", "");
                Set<Item> its = items.getOrDefault(((Number) e.getKey()).intValue(), Set.of());
                if (its.isEmpty()) continue;
                boolean gem = its.stream().anyMatch(i -> BuiltInRegistries.ITEM.getKey(i).getPath().contains("gem"));
                Metal m = MetalCatalog.metal(found, name, gem);
                if (m == null) continue;
                m.items.addAll(its);
                String level = MetalCatalog.level(intField(tm, "harvestLevel", 2));
                int durability = intField(tm, "durability", 250);
                // Tinkers: mining speed in hundredths (iron 600), attack as the head's damage bonus (iron 2); no enchantability (a mid value)
                m.stats = new Stats(MetalCatalog.uses(durability, level), intField(tm, "miningspeed", 600) / 100.0F, intField(tm, "attack", 2), 12, level,
                        "Tinkers material " + LegacyAccess.getField(tm, "materialName") + MetalCatalog.unbreakableNote(durability));
                int color = intField(tm, "primaryColor", 0);
                if (color != 0) m.color = color & 0xFFFFFF;
                int reinforced = intField(tm, "reinforced", 0);
                if (reinforced > 0) m.traits.put("reinforced", String.valueOf(reinforced));
                try {
                    float stonebound = ((Number) LegacyAccess.getField(tm, "stonebound")).floatValue();
                    if (stonebound != 0) m.traits.put("stonebound", String.valueOf(stonebound));
                } catch (RuntimeException ignored) {
                    // no stonebound field
                }
                try {
                    Object ability = LegacyAccess.getField(tm, "ability");
                    if (ability != null && !String.valueOf(ability).isBlank()) m.traits.put("ability", String.valueOf(ability));
                } catch (RuntimeException ignored) {
                    // no ability field
                }
                m.traits.put("source", String.valueOf(LegacyAccess.getField(tm, "materialName")));
                added++;
            }
            LOG.info("Read {} Tinkers' Construct materials", added);
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Could not read the Tinkers' Construct materials", e);
        }
    }

    /** Tinkers material id -> the items PatternBuilder makes its parts from (one ingot's worth: the ingot, gem or plank, not shards or blocks). */
    public static Map<Integer, Set<Item>> tinkersItems() {
        Map<Integer, Set<Item>> out = new HashMap<>();
        Class<?> builderClass = tinkers("tconstruct.library.crafting.PatternBuilder");
        if (builderClass == null) return out;
        Object builder = LegacyAccess.getStatic(builderClass, "instance");
        List<?> keys = (List<?>) LegacyAccess.getField(builder, "materials");
        Map<?, ?> sets = (Map<?, ?>) LegacyAccess.getField(builder, "materialSets");
        Class<?> stackClass = legacyStackClass();
        for (Object key : keys) {
            try {
                Object set = sets.get(LegacyAccess.getField(key, "key"));
                Object item = LegacyAccess.getField(key, "item");
                if (set == null || item == null || stackClass == null) continue;
                if (intField(key, "value", 2) != 2) continue;
                int damage = intField(key, "damage", 0);
                Object legacy = LegacyAccess.newInstance(stackClass, item, 1, damage == 32767 ? 0 : damage);
                ItemStack modern = LegacyItems.fromLegacy(legacy);
                if (modern.isEmpty()) continue;
                out.computeIfAbsent(intField(set, "materialID", -1), k -> new LinkedHashSet<>()).add(modern.getItem());
            } catch (RuntimeException | LinkageError e) {
                // an entry that does not resolve is left out
            }
        }
        return out;
    }

    /** The 1.7.10 shim's {@code ItemStack} class, found from a converted stack (never named). */
    public static Class<?> legacyStackClass() {
        try {
            Object s = LegacyItems.toLegacy(new ItemStack(Items.STICK), LegacyVersion.V1_7_10);
            return s == null ? null : s.getClass();
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    public static int intField(Object o, String name, int fallback) {
        try {
            Object v = LegacyAccess.getField(o, name);
            return v instanceof Number n ? n.intValue() : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    // ------------------------------------------------------------------ helpers

    /** "RefinedIron" -> "refined_iron". */
    public static String snake(String camel) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < camel.length(); i++) {
            char c = camel.charAt(i);
            if (Character.isUpperCase(c) && i > 0 && !Character.isUpperCase(camel.charAt(i - 1))) sb.append('_');
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }
}
