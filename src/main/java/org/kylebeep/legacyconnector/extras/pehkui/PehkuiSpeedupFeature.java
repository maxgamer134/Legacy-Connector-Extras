package org.kylebeep.legacyconnector.extras.pehkui;

import java.util.List;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;

/**
 * Pehkui reads several scales of every entity in each entity search (hit tests, collisions); with this on it answers them from its own cached value
 * (the {@code Pehkui*Mixin} classes). Only for packs that have Pehkui: Legacy Connector itself does not use it.
 *
 * <p>Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): {@code compat/pehkui}, {@code mixin/compat/Pehkui*}.
 */
public final class PehkuiSpeedupFeature implements ExtrasFeature {
    /** Read for every scanned entity, so a plain field: set once while the game starts, before any world exists. */
    public static boolean on;

    @Override
    public String key() {
        return "pehkui_speedup";
    }

    @Override
    public String description() {
        return "Pehkui answers the scales it is asked for in every entity search from its cached value. The sizes stay the same.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("pehkui");
    }

    @Override
    public void commonSetup() {
        on = true;
    }
}
