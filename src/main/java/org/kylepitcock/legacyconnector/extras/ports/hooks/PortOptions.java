package org.kylepitcock.legacyconnector.extras.ports.hooks;

import org.kylepitcock.legacyconnector.extras.ExtrasConfig;

/** Options of the port fixes (section {@code options.port_fixes} of the Extras config). */
public final class PortOptions {
    private PortOptions() {}

    /** LOTR weapons use 1.21's attack cooldown and attributes; LOTR's own attack timer is off (default true). */
    public static boolean lotrModernCombat() {
        return ExtrasConfig.option("port_fixes", "lotr_modern_combat", true);
    }

    /** RotaryCraft, ReactorCraft and ChromatiCraft WAILA bodies keep their tank lines (Jade shows the tanks already; default false). */
    public static boolean reikaWailaTankLines() {
        return ExtrasConfig.option("port_fixes", "reika_waila_tank_lines", false);
    }
}
