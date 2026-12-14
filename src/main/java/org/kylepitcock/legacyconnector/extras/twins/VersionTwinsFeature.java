/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): core/VersionTwins, rebuilt on the addon API 0.5.
 */
package org.kylepitcock.legacyconnector.extras.twins;

import org.kylepitcock.legacyconnector.extras.ExtrasFeature;

/** One mod in two legacy versions (a 1.7.10 jar and a 1.12.2 jar of the same mod): the same item of both is one thing. */
public final class VersionTwinsFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "version_twins";
    }

    @Override
    public String description() {
        return "One mod in two legacy versions: legacy recipes make the newer version's item and take either, and each version's code reads the "
                + "other's plain blocks as its own (needs Legacy Connector API 0.5).";
    }

    @Override
    public void onLegacyLoadComplete() {
        VersionTwins.apply();
    }

    @Override
    public void commonSetup() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(VersionTwins::tooltip);
    }
}
