/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/machines/OwnItems, on modern stacks and the addon
 * API's ore dictionary view (LegacyOreDictionary, API 0.4).
 */
package org.kylebeep.legacyconnector.extras.machines;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyApi;
import org.kylebeep.legacyconnector.api.LegacyOreDictionary;
import org.kylebeep.legacyconnector.api.LegacyVersion;

/**
 * A recipe one machine hands another makes the receiving mod's own items: a grinder taught to crush another mod's ore gives its own dust, not
 * the first registered mod's. The receiving mod is the one whose items the machine's own recipes make most (vanilla aside); an output is swapped
 * for that mod's item under one of its ore dictionary names, with the same count. Inputs stay as they are, so the machine still takes every mod's
 * ores; vanilla items and outputs the mod has no counterpart of stay too.
 */
public final class OwnItems {
    private OwnItems() {}

    /** Ore-processing stages: inputs under these ore dictionary prefixes are processed by each mod's own rules only, never shared. */
    private static final String[] ORE_STAGES = {"ore", "cluster", "crushed", "dirtyGravel", "purified", "reduced", "clump", "shard", "crystal"};

    /** The mod that owns most of these outputs, vanilla left out; null when none is known. */
    static String home(List<ItemStack> outputs) {
        Map<String, Integer> counts = new HashMap<>();
        for (ItemStack s : outputs) {
            String owner = owner(s);
            if (owner != null && !owner.equals("minecraft")) counts.merge(owner, 1, Integer::sum);
        }
        String best = null;
        int most = 0;
        for (var e : counts.entrySet()) {
            if (e.getValue() > most) {
                most = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }

    /** {@code s}, or the home mod's own item of the same ore dictionary entry with the same count. */
    public static ItemStack fit(ItemStack s, String home) {
        if (s == null || s.isEmpty() || home == null) return s;
        String own = owner(s);
        if (own == null || own.equals(home) || own.equals("minecraft")) return s;
        try {
            LegacyVersion version = LegacyApi.versionOfNamespace(home).orElse(LegacyVersion.V1_7_10);
            for (String name : LegacyOreDictionary.namesOf(s)) {
                for (ItemStack candidate : LegacyOreDictionary.stacks(name, version)) {
                    if (home.equals(owner(candidate))) return candidate.copyWithCount(s.getCount());
                }
            }
        } catch (RuntimeException | LinkageError e) {
            // keep the original
        }
        return s;
    }

    /** Whether the stack is an ore or an ore-processing intermediate ({@code ore<X>}, {@code cluster<X>}, {@code crushed<X>}, ...). */
    public static boolean isOre(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        try {
            for (String name : LegacyOreDictionary.namesOf(s)) if (stage(name)) return true;
        } catch (RuntimeException | LinkageError e) {
            // unknown: not an ore
        }
        return false;
    }

    /** Whether an ore dictionary name is an ore-processing stage of a material ({@code oreTin}, {@code crushedCopper}). */
    static boolean stage(String name) {
        for (String stage : ORE_STAGES) {
            if (name.length() > stage.length() && name.startsWith(stage) && Character.isUpperCase(name.charAt(stage.length()))) return true;
        }
        return false;
    }

    /** The mod (registry namespace) of the stack's item, or null. */
    public static String owner(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        return BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace();
    }
}
