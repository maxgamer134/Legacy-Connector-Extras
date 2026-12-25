/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): the fixes to individual 1.7.10 mods.
 */
package org.kylepitcock.legacyconnector.extras.ports;

import java.util.List;
import org.kylepitcock.legacyconnector.extras.ExtrasFeature;

/**
 * Fixes to individual 1.7.10 mods (wrong NBT keys, inverted checks, dupes, crashes on missing data, shared static state), found while
 * those mods were rewritten for NeoForge 1.21.1 by hand. The bytecode edits run in Legacy Connector's loader while the mods' jars are
 * translated ({@link org.kylepitcock.legacyconnector.extras.ports.patch.PortPatcher}); the helpers they call run here
 * ({@code ports.hooks}).
 */
public final class PortFixesFeature implements ExtrasFeature {
    public static final String KEY = "port_fixes";

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String description() {
        return "Fixes to individual 1.7.10 mods (crashes, dupes, wrong saved data), made to their classes while Legacy Connector translates them "
                + "(needs Legacy Connector loader API 1.0). A change re-translates the fixed mods.";
    }

    @Override
    public void defineOptions(net.neoforged.neoforge.common.ModConfigSpec.Builder b) {
        b.comment("LOTR weapons use 1.21's attack cooldown and attributes, and LOTR's own attack timer is off.").define("lotr_modern_combat", true);
        b.comment("RotaryCraft, ReactorCraft and ChromatiCraft WAILA bodies keep their tank lines (Jade shows the tanks already).")
                .define("reika_waila_tank_lines", false);
    }

    @Override
    public void commonSetup() {
        org.kylepitcock.legacyconnector.extras.ports.hooks.PortFx.install();
    }

    @Override
    public List<String> requiredMods() {
        return List.of();
    }
}
