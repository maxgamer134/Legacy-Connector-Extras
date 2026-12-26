package org.kylebeep.legacyconnector.extras.betweenlands;

import java.util.List;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;

/** The Betweenlands' tool weakness for tools its own rule does not know, and the Mirebound modifier that lifts it ({@link SwampWeakness}). */
public final class BetweenlandsToolsFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "betweenlands_tools";
    }

    @Override
    public String description() {
        return "Tetra, Tinkers' Construct 1.7.10 and other mods' special tools are weakened in the Betweenlands like ordinary tools. "
                + "The Mirebound effect (Tetra: octine, valonite) or modifier (Tinkers: valonite shard + octine ingot) lifts it.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("thebetweenlands");
    }

    @Override
    public void onLegacyLoadComplete() {
        SwampWeakness.install();
        MireboundTinkers.register();
    }
}
