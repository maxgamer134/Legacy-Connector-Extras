package org.kylepitcock.legacyconnector.extras.thaumcraft;

import java.util.List;
import org.kylepitcock.legacyconnector.extras.ExtrasFeature;
import org.kylepitcock.legacyconnector.extras.thaumcraft.patch.ModernAspectsPatcher;

/** Thaumcraft 4 aspects for blocks and items newer than 1.7.10 ({@link Tc4ModernAspects}). */
public final class ModernAspectsFeature implements ExtrasFeature {
    @Override
    public String key() {
        return ModernAspectsPatcher.KEY;
    }

    @Override
    public String description() {
        return "Gives Thaumcraft 4 aspects to blocks and items newer than Minecraft 1.7.10 (granite, amethyst, sculk, coral, weathered copper, "
                + "other mods' blocks), so they can be scanned and melted down. Aspects Thaumcraft or an add-on already gives stay as they are.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("thaumcraft");
    }

    @Override
    public void onLegacyLoadComplete() {
        Tc4ModernAspects.register();
    }

    @Override
    public void commonSetup() {
        ModernAspectsEvents.register();
    }

    @Override
    public void clientSetup() {
        ModernAspectsClient.register();
    }
}
