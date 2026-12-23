package org.kylebeep.legacyconnector.extras.tetra.cloaks;

import java.util.List;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;

/**
 * Keeps the generated Tetra materials of progress-gated items hidden while their items are: names, stats and tooltips read as obfuscated text
 * until Databank reveals the item ({@link TetraCloaks}). Client side only; the server is unaffected.
 *
 * <p>Carried over from maxgamer134's Legacy Connector fork (MIT): {@code TetraCloaks}, {@code TetraWorkbenchStatsCloakMixin},
 * {@code TetraMagicCapacityCloakMixin}.
 */
public final class TetraCloaksFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "tetra_cloaks";
    }

    @Override
    public String description() {
        return "Hides the names and stats of generated Tetra materials whose items a progress mod (Databank) still hides from the player.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("tetra", "databank");
    }

    @Override
    public void clientSetup() {
        TetraCloaks.enable();
        TetraCloaks.Client.register();
    }
}
