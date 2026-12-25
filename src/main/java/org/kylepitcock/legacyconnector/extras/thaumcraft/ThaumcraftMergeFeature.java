/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): the Thaumcraft 4 + 6 merge.
 */
package org.kylepitcock.legacyconnector.extras.thaumcraft;

import org.kylepitcock.legacyconnector.extras.ExtrasFeature;

/**
 * Thaumcraft 4 (1.7.10) and Thaumcraft 6 (1.12.2) installed together are one Thaumcraft: Thaumcraft 6's arcane workbench, crucible and
 * infusion matrix also make Thaumcraft 4's recipes, warp is one pool, Thaumcraft 4's flux is Thaumcraft 6's aura flux, and research counts
 * in both. The class edits run in Legacy Connector's loader ({@code patch.ThaumcraftMergePatcher}); every part here checks that both
 * versions are present and does nothing otherwise. Results of one version's recipe made by the other become the newer version's item
 * through {@code version_twins}.
 */
public final class ThaumcraftMergeFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "thaumcraft_merge";
    }

    @Override
    public String description() {
        return "Thaumcraft 4 and Thaumcraft 6 installed together are one Thaumcraft: shared recipes in Thaumcraft 6's arcane workbench, crucible and "
                + "infusion matrix, one warp, Thaumcraft 4's flux as aura flux, research that counts in both (needs Legacy Connector loader API 1.0 "
                + "and API 0.5; does nothing unless both are installed).";
    }

    @Override
    public void onLegacyLoadComplete() {
        Tc4Tc6Research.apply();
        Tc4FluxInTc6.register();
    }

    @Override
    public void commonSetup() {
        Tc4NeiAllResearch.register();
    }
}
