package org.kylebeep.legacyconnector.extras.enderio;

import org.kylebeep.legacyconnector.extras.ExtrasFeature;

/**
 * Ender IO 1.7.10 and 1.12.2 installed together: the 1.12.2 machines also make the 1.7.10 recipes ({@link EnderIOMachineMerge}). Does nothing unless
 * both are installed.
 *
 * <p>Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): {@code compat/enderio/EnderIOMachineMerge}.
 */
public final class EnderIOMergeFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "enderio_merge";
    }

    @Override
    public String description() {
        return "Ender IO 1.7.10 and 1.12.2 installed together: the 1.12.2 SAG Mill, Alloy Smelter, Slice'n'Splice, Vat, Enchanter and Soul Binder also "
                + "make the 1.7.10 machines' recipes, where 1.12.2 has none of its own (does nothing unless both are installed). Off by default.";
    }

    /** Off: the machines know the added recipes, but nobody has made one of them in a game yet. */
    @Override
    public boolean defaultEnabled() {
        return false;
    }

    @Override
    public void onLegacyLoadComplete() {
        EnderIOMachineMerge.apply();
    }
}
