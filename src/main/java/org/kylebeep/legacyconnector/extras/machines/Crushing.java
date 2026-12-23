/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/machines/Crushing, on modern stacks and the addon
 * API (LegacyOreDictionary, API 0.4); the machines' own APIs are reached through LegacyAccess by their adapters.
 */
package org.kylebeep.legacyconnector.extras.machines;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyOreDictionary;
import org.kylebeep.legacyconnector.api.LegacyVersion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cross-machine crushing: every crusher of the pack (a 1.7.10 pulverizer or grinder) learns what the others crush. Machine adapters ({@link Machine})
 * say what their machine crushes and how to add a recipe to it, through the mod's own API. Once every legacy mod has loaded, the hub gathers every
 * machine's recipes, adds the two rules every crusher mod follows for each metal that has an ore and a dust in the ore dictionary (ore -> 2 dust,
 * ingot -> dust), and (when teaching is on) gives each machine the recipes for inputs it does not take yet, with its own mod's items as outputs
 * ({@link OwnItems}). Modern machines fed from data packs (Create) read {@link #all()}.
 */
public final class Crushing {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/Crushing");

    /** One crushing: input, main output, second output ({@link ItemStack#EMPTY} when none) with its chance in percent (0-100). Counts are the stacks'. */
    public record Recipe(ItemStack input, ItemStack output, ItemStack secondary, int chance, String source) {}

    /** A crushing machine of one mod. */
    public interface Machine {
        String name();

        /** Whether the machine's mod is loaded. */
        boolean available();

        /** What it crushes now. */
        List<Recipe> recipes();

        /** Whether it already takes this input. */
        boolean accepts(ItemStack input);

        /** Adds a recipe through the mod's API; false when the mod refused it. */
        boolean add(Recipe recipe);

        /** Whether the machine learns other machines' recipes (ore processing is never shared: {@link OwnItems#isOre}). */
        default boolean learns() {
            return true;
        }
    }

    static final List<Machine> MACHINES = new CopyOnWriteArrayList<>();
    private static volatile List<Recipe> all = List.of();

    private Crushing() {}

    /** Every crushing recipe of the pack (legacy machines' and the ore dictionary rules), once the legacy mods have loaded. */
    public static List<Recipe> all() {
        return all;
    }

    /** Gathers every machine's recipes; with {@code teach}, gives each available machine the recipes for inputs it does not take yet. */
    static synchronized void share(boolean teach) {
        List<Machine> machines = new ArrayList<>();
        for (Machine m : MACHINES) {
            try {
                if (m.available()) machines.add(m);
            } catch (RuntimeException | LinkageError e) {
                // not installed
            }
        }
        // one recipe per input item: the first machine that has one wins, the ore dictionary rules come last
        Map<Object, Recipe> byInput = new LinkedHashMap<>();
        Map<Machine, String> homes = new IdentityHashMap<>();
        for (Machine m : machines) {
            try {
                List<Recipe> own = m.recipes();
                List<ItemStack> outputs = new ArrayList<>();
                for (Recipe r : own) if (valid(r)) outputs.add(r.output());
                homes.put(m, OwnItems.home(outputs));
                for (Recipe r : own) if (valid(r)) byInput.putIfAbsent(r.input().getItem(), r);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Could not read the recipes of {}", m.name(), e);
            }
        }
        for (Recipe r : oreDictionaryRules()) byInput.putIfAbsent(r.input().getItem(), r);
        all = List.copyOf(byInput.values());
        if (!teach || machines.isEmpty()) {
            LOG.info("Crushing recipes gathered: {} (machines: {})", all.size(), machines.stream().map(Machine::name).toList());
            return;
        }
        List<String> report = new ArrayList<>();
        for (Machine m : machines) {
            if (!m.learns()) {
                report.add(m.name() + " (own rules)");
                continue;
            }
            int added = 0;
            String home = homes.get(m);
            for (Recipe r : all) {
                if (OwnItems.isOre(r.input())) continue; // ore processing stays each mod's own
                try {
                    // the machine's own mod's items come out (its dust, not the first registered mod's)
                    if (!m.accepts(r.input()) && m.add(new Recipe(r.input(), OwnItems.fit(r.output(), home), OwnItems.fit(r.secondary(), home), r.chance(), r.source()))) added++;
                } catch (RuntimeException | LinkageError e) {
                    LOG.debug("{} refused {}", m.name(), r, e);
                }
            }
            report.add(m.name() + " +" + added);
        }
        LOG.info("Crushing shared between machines: {} recipes; added {}", all.size(), report);
    }

    /** Ore -> 2 dust and ingot -> dust (gem -> dust) for every material the 1.7.10 ore dictionary has an ore or ingot and a dust of. */
    static List<Recipe> oreDictionaryRules() {
        List<Recipe> out = new ArrayList<>();
        LegacyVersion v = LegacyVersion.V1_7_10;
        List<String> names;
        try {
            names = LegacyOreDictionary.names(v);
        } catch (RuntimeException | LinkageError e) {
            return out;
        }
        for (String name : names) {
            String material = material(name, "dust");
            if (material == null) continue;
            List<ItemStack> dusts = LegacyOreDictionary.stacks(name, v);
            if (dusts.isEmpty()) continue;
            ItemStack dust = dusts.get(0);
            for (ItemStack ore : LegacyOreDictionary.stacks("ore" + material, v)) out.add(rule(ore, dust, 2));
            for (ItemStack ingot : LegacyOreDictionary.stacks("ingot" + material, v)) out.add(rule(ingot, dust, 1));
            for (ItemStack gem : LegacyOreDictionary.stacks("gem" + material, v)) out.add(rule(gem, dust, 1));
        }
        return out;
    }

    /** The material of an ore dictionary name with that prefix ({@code dustTin} -> {@code Tin}), null when it has none. */
    static String material(String name, String prefix) {
        if (!name.startsWith(prefix) || name.length() <= prefix.length() || !Character.isUpperCase(name.charAt(prefix.length()))) return null;
        return name.substring(prefix.length());
    }

    private static Recipe rule(ItemStack input, ItemStack dust, int count) {
        return new Recipe(input.copyWithCount(1), dust.copyWithCount(count), ItemStack.EMPTY, 0, "ore dictionary");
    }

    private static boolean valid(Recipe r) {
        return r != null && r.input() != null && !r.input().isEmpty() && r.output() != null && !r.output().isEmpty()
                && !BuiltInRegistries.ITEM.getKey(r.input().getItem()).equals(BuiltInRegistries.ITEM.getDefaultKey());
    }
}
