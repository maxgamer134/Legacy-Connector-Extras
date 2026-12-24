package org.kylebeep.legacyconnector.extras.smeltery;

import org.kylebeep.legacyconnector.extras.ExtrasFeature;

/**
 * Tinkers' Construct 1.7.10 and 1.12.2 installed together: the 1.12.2 smeltery also melts, alloys and casts what the 1.7.10 one does
 * ({@link TinkersSmelteryMerge}). Does nothing unless both run.
 *
 * <p>Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): {@code compat/tinkers/TinkersSmelteryMerge}.
 */
public final class SmelteryMergeFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "tinkers_smeltery_merge";
    }

    @Override
    public String description() {
        return "Tinkers' Construct 1.7.10 and 1.12.2 installed together: the 1.12.2 smeltery, casting table and basin also take the 1.7.10 melting, "
                + "alloy, casting and fuel recipes, where 1.12.2 has none of its own (does nothing unless both are installed).";
    }

    @Override
    public void onLegacyLoadComplete() {
        TinkersSmelteryMerge.apply();
    }
}
