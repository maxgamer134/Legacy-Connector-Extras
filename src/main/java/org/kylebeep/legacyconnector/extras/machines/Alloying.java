/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/machines/Alloying, on modern stacks.
 */
package org.kylebeep.legacyconnector.extras.machines;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cross-machine alloying, the counterpart of {@link Crushing}: every alloy maker of the pack (an induction smelter) learns the alloys the others
 * make. After every legacy mod's postInit the hub gathers the machines' alloys (one per output item and input set; the first registered machine
 * wins) and (when teaching is on) gives each machine the alloys it does not make yet, with its own mod's ingot as output ({@link OwnItems}). Modern
 * machines fed from data packs (Create's mixer) read {@link #all()}.
 */
public final class Alloying {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/Alloying");

    /** One alloy: the inputs (each with its count) and the output (with its count). */
    public record Alloy(List<ItemStack> inputs, ItemStack output, String source) {}

    public interface Machine {
        String name();

        boolean available();

        List<Alloy> recipes();

        /** Whether the machine already makes this alloy's output (or takes these inputs). */
        boolean accepts(Alloy alloy);

        /** Adds the alloy through the mod's API; false when the machine cannot make it (too many inputs). */
        boolean add(Alloy alloy);

        default boolean learns() {
            return true;
        }
    }

    static final List<Machine> MACHINES = new CopyOnWriteArrayList<>();
    private static volatile List<Alloy> all = List.of();

    private Alloying() {}

    public static List<Alloy> all() {
        return all;
    }

    static synchronized void share(boolean teach) {
        List<Machine> machines = new ArrayList<>();
        for (Machine m : MACHINES) {
            try {
                if (m.available()) machines.add(m);
            } catch (RuntimeException | LinkageError e) {
                // not installed
            }
        }
        Map<String, Alloy> byOutput = new LinkedHashMap<>();
        Map<Machine, String> homes = new IdentityHashMap<>();
        for (Machine m : machines) {
            try {
                List<Alloy> own = m.recipes();
                List<ItemStack> outputs = new ArrayList<>();
                for (Alloy a : own) if (valid(a)) outputs.add(a.output());
                homes.put(m, OwnItems.home(outputs));
                for (Alloy a : own) if (valid(a)) byOutput.putIfAbsent(key(a), a);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Could not read the alloys of {}", m.name(), e);
            }
        }
        all = List.copyOf(byOutput.values());
        if (!teach || machines.size() < 2) {
            LOG.info("Alloys gathered: {} (machines: {})", all.size(), machines.stream().map(Machine::name).toList());
            return;
        }
        List<String> report = new ArrayList<>();
        for (Machine m : machines) {
            if (!m.learns()) {
                report.add(m.name() + " (own alloys)");
                continue;
            }
            int added = 0;
            String home = homes.get(m);
            for (Alloy a : all) {
                try {
                    // the machine's own mod's ingot comes out, not the first registered mod's
                    Alloy fitted = new Alloy(a.inputs(), OwnItems.fit(a.output(), home), a.source());
                    if (!m.accepts(a) && !m.accepts(fitted) && m.add(fitted)) added++;
                } catch (RuntimeException | LinkageError e) {
                    LOG.debug("{} refused {}", m.name(), a, e);
                }
            }
            report.add(m.name() + " +" + added);
        }
        LOG.info("Alloys shared between machines: {} alloys; added {}", all.size(), report);
    }

    private static boolean valid(Alloy a) {
        if (a == null || a.output() == null || a.output().isEmpty() || a.inputs().size() < 2) return false;
        for (ItemStack s : a.inputs()) if (s == null || s.isEmpty()) return false;
        return true;
    }

    /** Output item and the set of input items: one entry per alloy, whatever the ratio. */
    private static String key(Alloy a) {
        TreeSet<String> in = new TreeSet<>();
        for (ItemStack s : a.inputs()) in.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        return BuiltInRegistries.ITEM.getKey(a.output().getItem()) + "<" + in;
    }
}
