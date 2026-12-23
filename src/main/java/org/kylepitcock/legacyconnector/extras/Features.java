package org.kylepitcock.legacyconnector.extras;

import java.util.List;
import net.neoforged.fml.ModList;

/** The registry of all features. Add a new feature here (and to the README table); {@code FeatureRegistryTest} checks both. */
public final class Features {
    /** All features, in README order.  */
    public static final List<ExtrasFeature> ALL = List.of(
            new org.kylepitcock.legacyconnector.extras.tetra.TetraMaterialsFeature(),
            new org.kylepitcock.legacyconnector.extras.tetra.TetraExtraMaterialsFeature(),
            new org.kylepitcock.legacyconnector.extras.tetra.traits.TetraTraitsFeature(),
            new org.kylepitcock.legacyconnector.extras.tetra.cloaks.TetraCloaksFeature(),
            new org.kylepitcock.legacyconnector.extras.tetra.TetraModelTypesFeature(),
            new org.kylepitcock.legacyconnector.extras.tinkers.TinkersMetalsFeature(),
            new org.kylepitcock.legacyconnector.extras.machines.MachineRecipesFeature(),
            new org.kylepitcock.legacyconnector.extras.create.CreateMachineRecipesFeature(),
            new org.kylepitcock.legacyconnector.extras.twins.VersionTwinsFeature(),
            new org.kylepitcock.legacyconnector.extras.ports.PortFixesFeature(),
            new org.kylepitcock.legacyconnector.extras.thaumcraft.ThaumcraftMergeFeature(),
            new org.kylepitcock.legacyconnector.extras.thaumcraft.ModernAspectsFeature());

    private Features() {}

    /** {@link #active(ExtrasFeature)} by config key (features that work together ask for each other this way); false for an unknown key. */
    public static boolean active(String key) {
        for (ExtrasFeature f : ALL) {
            if (f.key().equals(key)) return active(f);
        }
        return false;
    }

    /** Whether a hosted legacy mod of that id (NeoForge id or the id it declared) runs: 1.7.10 and 1.12.2 mods are not in NeoForge's mod list. */
    private static boolean legacyLoaded(String id) {
        try {
            return org.kylepitcock.legacyconnector.api.LegacyApi.isLoaded(id);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** Whether the feature is switched on in the config, the master switch is on, and its required mods are installed (modern or legacy). */
    public static boolean active(ExtrasFeature feature) {
        try {
            if (!ExtrasConfig.MASTER.get() || !ExtrasConfig.enabled(feature)) return false;
        } catch (IllegalStateException notLoaded) {
            return false; // the config is not loaded yet: nothing is switched on
        }
        ModList mods = ModList.get();
        for (String id : feature.requiredMods()) {
            if (!(mods != null && mods.isLoaded(id)) && !legacyLoaded(id)) return false;
        }
        return true;
    }
}
