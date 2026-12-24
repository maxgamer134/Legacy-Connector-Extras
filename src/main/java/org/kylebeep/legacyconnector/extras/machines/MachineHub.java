package org.kylebeep.legacyconnector.extras.machines;

import org.kylebeep.legacyconnector.extras.Features;
import org.slf4j.LoggerFactory;

/**
 * Runs the crushing and alloying hubs once, at LOAD_COMPLETE (every legacy mod ran postInit): gathers every machine's recipes for the modern
 * machines that read them ({@code create_machine_recipes}), and, while {@code machine_recipes} is on, teaches each legacy machine the others'
 * recipes and lets Thermal Expansion run its own ore rules over every ore of the pack.
 */
public final class MachineHub {
    public static final String KEY = "machine_recipes";
    private static boolean ran;

    private MachineHub() {}

    static {
        // the first registered machine's recipe wins for an input both have
        Crushing.MACHINES.add(new ThermalPulverizer());
        Crushing.MACHINES.add(new RotaryGrinder());
        Crushing.MACHINES.add(new EnderIOSagMill(false));
        Crushing.MACHINES.add(new EnderIOSagMill(true));
        Alloying.MACHINES.add(new ThermalSmelter());
        Alloying.MACHINES.add(new EnderIOAlloySmelter(false));
        Alloying.MACHINES.add(new EnderIOAlloySmelter(true));
        Alloying.MACHINES.add(new TinkersSmeltery());
    }

    /** Once per launch, whichever feature asks first. */
    public static synchronized void run() {
        if (ran) return;
        ran = true;
        boolean teach = Features.active(KEY);
        try {
            Crushing.share(teach);
            Alloying.share(teach);
            if (teach) ThermalOreRules.apply();
        } catch (RuntimeException | LinkageError e) {
            LoggerFactory.getLogger("LegacyConnectorExtras/Machines").warn("Machine recipes could not be shared", e);
        }
    }
}
