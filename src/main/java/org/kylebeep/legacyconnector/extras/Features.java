package org.kylebeep.legacyconnector.extras;

import java.util.List;
import net.neoforged.fml.ModList;

/** The registry of all features. Add a new feature here (and to the README table); {@code FeatureRegistryTest} checks both. */
public final class Features {
    /**
     * All features, in README order, which is also the order they run in: a mod's two versions are paired first ({@code version_twins}), then its machines
     * are merged, then the machines of different mods learn from each other ({@code machine_recipes}).
     */
    public static final List<ExtrasFeature> ALL = List.of(
            new org.kylebeep.legacyconnector.extras.tetra.TetraMaterialsFeature(),
            new org.kylebeep.legacyconnector.extras.tetra.TetraExtraMaterialsFeature(),
            new org.kylebeep.legacyconnector.extras.tetra.traits.TetraTraitsFeature(),
            new org.kylebeep.legacyconnector.extras.tetra.cloaks.TetraCloaksFeature(),
            new org.kylebeep.legacyconnector.extras.tetra.TetraModelTypesFeature(),
            new org.kylebeep.legacyconnector.extras.tinkers.TinkersMetalsFeature(),
            new org.kylebeep.legacyconnector.extras.twins.VersionTwinsFeature(),
            new org.kylebeep.legacyconnector.extras.enderio.EnderIOMergeFeature(),
            new org.kylebeep.legacyconnector.extras.smeltery.SmelteryMergeFeature(),
            new org.kylebeep.legacyconnector.extras.machines.MachineRecipesFeature(),
            new org.kylebeep.legacyconnector.extras.create.CreateMachineRecipesFeature(),
            new org.kylebeep.legacyconnector.extras.ports.PortFixesFeature(),
            new org.kylebeep.legacyconnector.extras.thaumcraft.ThaumcraftMergeFeature(),
            new org.kylebeep.legacyconnector.extras.ores.ModernOreShapesFeature(),
            new org.kylebeep.legacyconnector.extras.groups.ItemGroupsFeature(),
            new org.kylebeep.legacyconnector.extras.thaumcraft.ModernAspectsFeature(),
            new org.kylebeep.legacyconnector.extras.pehkui.PehkuiSpeedupFeature(),
            new org.kylebeep.legacyconnector.extras.sable.SableSaveLockFeature(),
            new org.kylebeep.legacyconnector.extras.chromaticraft.PylonTagFeature(),
            new org.kylebeep.legacyconnector.extras.chromaticraft.CaveCrystalFeature(),
            new org.kylebeep.legacyconnector.extras.witchery.GentleTownWallFeature());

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
            return org.kylebeep.legacyconnector.api.LegacyApi.isLoaded(id);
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
