/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): core/VersionTwins, rebuilt on the addon API 0.5.
 */
package org.kylepitcock.legacyconnector.extras.twins;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.kylepitcock.legacyconnector.api.LegacyAccess;
import org.kylepitcock.legacyconnector.api.LegacyApi;
import org.kylepitcock.legacyconnector.api.LegacyBlocks;
import org.kylepitcock.legacyconnector.api.LegacyItems;
import org.kylepitcock.legacyconnector.api.LegacyMod;
import org.kylepitcock.legacyconnector.api.LegacyRecipes;
import org.kylepitcock.legacyconnector.api.LegacyVersion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One mod in two legacy versions of the pack (a 1.7.10-platform jar and a 1.12.2-platform jar of the same mod): the same block or item of
 * both is one thing. Mods are the same when their main class is the same (relocation prefixes aside) or their legacy id is; ids are not
 * trusted alone, since unrelated mods share ids. Their items are paired by English name (from each jar's own {@code en_US} language file,
 * so a dedicated server pairs them too), and only when enough of them match, never by name alone.
 *
 * <p>For each pair the newer version's item is the one made: translated legacy recipes make it and take either version's item
 * ({@link LegacyRecipes}), and its tooltip names both versions. Plain blocks (no block entity) of each version read as the other's to that
 * version's code ({@link LegacyBlocks#readAs}): a multiblock of both versions' bricks is whole for either controller. Both items stay
 * registered; worlds and each mod's own code keep theirs. Not done here (the fork did them in the core): hiding the older item from
 * recipe viewers, and placing the newer block when older code places a paired one.
 */
public final class VersionTwins {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/VersionTwins");
    /** Pairs below this many matching names, or below this share of the smaller mod's items, are not the same content. */
    static final int MIN_MATCHES = 5;
    static final double MIN_SHARE = 0.3;
    private static final List<String[]> RENAMED = readRenamed();
    /** The shown (newer) item -> "Mod 1.7.10 & Mod 1.12.2". */
    private static final Map<Item, String> LABELS = new ConcurrentHashMap<>();
    private static boolean applied;

    private VersionTwins() {}

    static synchronized void apply() {
        if (applied) return;
        applied = true;
        try {
            if (!apiAtLeast05()) {
                LOG.info("Legacy Connector API {} has no recipe changes or block read-as (0.5): version twins are off", LegacyApi.API_VERSION);
                return;
            }
        } catch (LinkageError e) {
            return;
        }
        int paired = 0;
        for (List<LegacyMod> group : groups()) {
            group.sort((a, b) -> Integer.compare(rank(a.minecraftVersion()), rank(b.minecraftVersion())));
            LegacyMod newest = group.get(group.size() - 1);
            for (LegacyMod older : group.subList(0, group.size() - 1)) {
                if (platform(older.minecraftVersion()) == platform(newest.minecraftVersion())) continue; // one platform: not this
                try {
                    paired += pair(older, newest);
                } catch (RuntimeException | LinkageError e) {
                    LOG.warn("Pairing {} and {} failed: {}", older.id(), newest.id(), e.toString());
                }
            }
        }
        if (paired > 0) LOG.info("Same mod in two versions: {} item(s) made once", paired);
    }

    static boolean apiAtLeast05() {
        String[] v = LegacyApi.API_VERSION.split("\\.");
        return Integer.parseInt(v[0]) > 0 || Integer.parseInt(v[1]) >= 5;
    }

    /** The mods that are one mod: the same main class (relocation prefix removed) or the same legacy id (a side-by-side copy's suffix removed). */
    private static List<List<LegacyMod>> groups() {
        Map<String, List<LegacyMod>> byKey = new LinkedHashMap<>();
        List<List<LegacyMod>> groups = new ArrayList<>();
        for (LegacyMod m : LegacyApi.mods()) {
            if (m.failed() || platform(m.minecraftVersion()) == null) continue;
            List<LegacyMod> group = null;
            for (String key : keys(m)) {
                List<LegacyMod> g = byKey.get(key);
                if (g == null || g == group) continue;
                if (group == null) {
                    group = g;
                } else {
                    for (LegacyMod x : g) if (!group.contains(x)) group.add(x);
                    List<LegacyMod> merged = group;
                    byKey.replaceAll((k, v) -> v == g ? merged : v);
                    groups.remove(g);
                }
            }
            if (group == null) {
                group = new ArrayList<>();
                groups.add(group);
            }
            if (!group.contains(m)) group.add(m);
            for (String key : keys(m)) byKey.put(key, group);
        }
        groups.removeIf(g -> g.size() < 2);
        return groups;
    }

    private static List<String> keys(LegacyMod m) {
        List<String> keys = new ArrayList<>();
        m.instance().ifPresent(o -> keys.add("class:" + baseClass(o.getClass().getName())));
        if (m.legacyId() != null) keys.add("id:" + baseId(m.legacyId()));
        keys.add("id:" + baseId(m.id()));
        return keys;
    }

    /** {@code thaumcraft} for {@code Thaumcraft} and for a side-by-side copy's {@code thaumcraft_l1710}. */
    static String baseId(String id) {
        return id.toLowerCase(Locale.ROOT).replaceFirst("_l[0-9]+$", "");
    }

    /** {@code a.b.Main} for {@code legacyconnector_relocated.v1_7_10.a.b.Main}. */
    static String baseClass(String name) {
        return name.replaceFirst("^legacyconnector_relocated\\.[^.]+\\.", "");
    }

    /** The platform whose code reads the world: 1.7.10 (1.2.5 to 1.7.10) or 1.12.2 (1.11.2, 1.12.2); null for the others. */
    static LegacyVersion platform(LegacyVersion v) {
        // by name: a Legacy Connector without 1.7.2 or 1.11.2 has no such constants
        return switch (v.name()) {
            case "V1_2_5", "V1_4_7", "V1_5_2", "V1_6_4", "V1_7_2", "V1_7_10" -> LegacyVersion.V1_7_10;
            case "V1_11_2", "V1_12_2" -> LegacyVersion.V1_12_2;
            default -> null;
        };
    }

    private static final List<String> ORDER = List.of("V1_2_5", "V1_4_7", "V1_5_2", "V1_6_4", "V1_7_2", "V1_7_10", "V1_11_2", "V1_12_2");

    private static int rank(LegacyVersion v) {
        int i = ORDER.indexOf(v.name());
        return i < 0 ? ORDER.size() : i;
    }

    private static int pair(LegacyMod older, LegacyMod newer) {
        if (older.id().equals(newer.id())) {
            LOG.info("{} ({}) and {} ({}) share the registry namespace {}: their items cannot be told apart, not paired", older.legacyId(),
                    older.minecraftVersion().id(), newer.legacyId(), newer.minecraftVersion().id(), older.id());
            return 0;
        }
        Map<String, ResourceLocation> a = byName(older);
        Map<String, ResourceLocation> b = byName(newer);
        Map<String, String> all = matches(a.keySet(), b.keySet(), RENAMED, baseId(older.id()), baseId(newer.id()));
        int smaller = Math.min(a.size(), b.size());
        int kept = all.size();
        if (kept < MIN_MATCHES || kept < smaller * MIN_SHARE) {
            LOG.info("{} ({}) and {} ({}) are one mod by name but share only {} of {} item names: not paired", older.legacyId(),
                    older.minecraftVersion().id(), newer.legacyId(), newer.minecraftVersion().id(), kept, smaller);
            return 0;
        }
        removeKeptApart(all, RENAMED, baseId(older.id()), baseId(newer.id()));
        String label = older.name() + " " + older.minecraftVersion().id() + " & " + newer.name() + " " + newer.minecraftVersion().id();
        int states = 0;
        for (var e : all.entrySet()) {
            ResourceLocation olderId = a.get(e.getKey());
            ResourceLocation newerId = b.get(e.getValue());
            String tagPath = "twins/" + newerId.getNamespace() + "/" + newerId.getPath();
            LegacyRecipes.sameThing(ResourceLocation.fromNamespaceAndPath("legacyconnector_extras", tagPath), List.of(newerId, olderId));
            LegacyRecipes.resultAs(olderId, newerId);
            LABELS.put(BuiltInRegistries.ITEM.get(newerId), label);
            TwinResults.pair(BuiltInRegistries.ITEM.get(olderId), BuiltInRegistries.ITEM.get(newerId));
            if (pairStates(olderId, older, newerId, newer)) states++;
        }
        LOG.info("{} ({}) and {} ({}) are one mod: {} of {} items paired, {} plain block(s) read as each other", older.legacyId(),
                older.minecraftVersion().id(), newer.legacyId(), newer.minecraftVersion().id(), all.size(), smaller, states);
        return all.size();
    }

    /** Older English name -> newer English name: names both have, plus renamed rows of the table whose both names exist. */
    static Map<String, String> matches(Set<String> older, Set<String> newer, List<String[]> renamed, String olderMod, String newerMod) {
        Map<String, String> all = new LinkedHashMap<>();
        for (String name : older) if (newer.contains(name)) all.put(name, name);
        for (String[] row : renamed) {
            if (!row[0].equals(olderMod) && !row[0].equals(newerMod)) continue;
            if (row[2].equals("-")) continue;
            if (older.contains(row[1]) && newer.contains(row[2]) && !all.containsKey(row[1])) all.put(row[1], row[2]);
        }
        return all;
    }

    /** Items the table keeps apart ("-" rows): counted as shared content, never paired. */
    static void removeKeptApart(Map<String, String> all, List<String[]> renamed, String olderMod, String newerMod) {
        for (String[] row : renamed) {
            if (!row[2].equals("-") || !row[0].equals(olderMod) && !row[0].equals(newerMod)) continue;
            all.keySet().removeIf(name -> name.equalsIgnoreCase(row[1]));
        }
    }

    /**
     * The block states two paired block items place: each version's code reads the other version's block as its own one. Blocks with a
     * block entity are left alone: the other version's code would get a tile entity of a class it does not know.
     */
    private static boolean pairStates(ResourceLocation olderId, LegacyMod older, ResourceLocation newerId, LegacyMod newer) {
        BlockState x = placedState(olderId, older);
        BlockState y = placedState(newerId, newer);
        if (x == null || y == null || x == y || x.hasBlockEntity() || y.hasBlockEntity()) return false;
        LegacyBlocks.readAs(x, y, platform(newer.minecraftVersion())); // newer code reads the older block as its own
        LegacyBlocks.readAs(y, x, platform(older.minecraftVersion())); // older code reads the newer block as its own
        return true;
    }

    /** The modern state a block item of a legacy mod places (its legacy block with the metadata of the item's damage), or null. */
    private static BlockState placedState(ResourceLocation itemId, LegacyMod mod) {
        try {
            Object stack = LegacyItems.toLegacy(new ItemStack(BuiltInRegistries.ITEM.get(itemId)), mod.minecraftVersion());
            if (stack == null) return null;
            Object item = LegacyAccess.invoke(stack, "getItem");
            if (item == null) return null;
            Optional<Class<?>> blockClass = LegacyApi.classOf(mod.id(), "net.minecraft.block.Block");
            if (blockClass.isEmpty()) return null;
            Object block = LegacyAccess.invokeStatic(blockClass.get(), "getBlockFromItem", item);
            if (block == null) return null;
            int damage = ((Number) LegacyAccess.invoke(stack, "getItemDamage")).intValue();
            int meta = ((Number) LegacyAccess.invoke(item, "getMetadata", damage)).intValue();
            BlockState state = LegacyBlocks.fromLegacy(block, meta).orElse(null);
            return state == null || state.isAir() ? null : state;
        } catch (RuntimeException | LinkageError e) {
            return null; // not a block item
        }
    }

    /** The mod's items by English name (lower case); names two of its items share are left out. */
    private static Map<String, ResourceLocation> byName(LegacyMod mod) {
        Map<String, String> lang = english(mod);
        Map<String, ResourceLocation> out = new HashMap<>();
        Set<String> doubled = new HashSet<>();
        for (var entry : BuiltInRegistries.ITEM.entrySet()) {
            ResourceLocation id = entry.getKey().location();
            if (!id.getNamespace().equals(mod.id())) continue;
            String name = englishName(new ItemStack(entry.getValue()), mod, lang);
            if (name == null) continue;
            if (out.putIfAbsent(name, id) != null) doubled.add(name);
        }
        doubled.forEach(out::remove);
        return out;
    }

    /** The English name of an item of the mod: its unlocalized name looked up in the jar's language file; null when it has none. */
    private static String englishName(ItemStack stack, LegacyMod mod, Map<String, String> lang) {
        try {
            Object legacy = LegacyItems.toLegacy(stack, mod.minecraftVersion());
            if (legacy == null) return null;
            Object key = LegacyAccess.invoke(legacy, "getUnlocalizedName");
            if (!(key instanceof String s)) return null;
            String name = lang.get(s + ".name");
            if (name == null) name = lang.get(s);
            return name == null || name.isBlank() ? null : name.strip().toLowerCase(Locale.ROOT);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** Every {@code assets/<domain>/lang/en_US.lang} (or {@code en_us.lang}) of the mod's jar, merged. */
    private static Map<String, String> english(LegacyMod mod) {
        Map<String, String> out = new HashMap<>();
        Path file = mod.file();
        if (file == null || !Files.isRegularFile(file)) return out;
        try (ZipFile zip = new ZipFile(file.toFile())) {
            for (var it = zip.entries(); it.hasMoreElements();) {
                ZipEntry e = it.nextElement();
                String n = e.getName().toLowerCase(Locale.ROOT);
                if (!n.startsWith("assets/") || !n.endsWith("/lang/en_us.lang")) continue;
                try (InputStream in = zip.getInputStream(e)) {
                    parseLang(new String(in.readAllBytes(), StandardCharsets.UTF_8), out);
                }
            }
        } catch (IOException e) {
            LOG.debug("Cannot read the language file of {}: {}", mod.id(), e.toString());
        }
        return out;
    }

    /** {@code key=value} lines; {@code #} comments; the first value of a key wins. */
    static void parseLang(String text, Map<String, String> out) {
        for (String line : text.split("\\R")) {
            if (line.isBlank() || line.startsWith("#")) continue;
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            out.putIfAbsent(line.substring(0, eq).strip(), line.substring(eq + 1));
        }
    }

    static List<String[]> readRenamed() {
        List<String[]> rows = new ArrayList<>();
        try (InputStream in = VersionTwins.class.getResourceAsStream("/extras/version-twins.tsv")) {
            if (in == null) return rows;
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] p = line.split("\t");
                if (p.length >= 3) rows.add(new String[] {p[0].strip().toLowerCase(Locale.ROOT), p[1].strip().toLowerCase(Locale.ROOT),
                        p[2].strip().toLowerCase(Locale.ROOT)});
            }
        } catch (IOException e) {
            LOG.warn("Could not read version-twins.tsv: {}", e.toString());
        }
        return rows;
    }

    static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) {
        if (LABELS.isEmpty()) return;
        String label = LABELS.get(e.getItemStack().getItem());
        if (label != null) e.getToolTip().add(Component.literal(label).withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
    }
}
