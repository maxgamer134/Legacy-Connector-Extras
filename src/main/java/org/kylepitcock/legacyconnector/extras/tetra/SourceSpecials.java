/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/tetra/SourceSpecials.
 */
package org.kylepitcock.legacyconnector.extras.tetra;

import com.google.gson.JsonObject;
import java.util.Map;
import org.kylepitcock.legacyconnector.api.LegacyApi;

/**
 * MOD-SPECIFIC: what a source mod adds to its own tool material beyond the material's data, carried over to the Tetra material made from it
 * (written only while {@code tetra_traits} is on). Each entry translates behaviour the named mod implements for its material, keyed by that mod
 * and the material's Tinkers name.
 *
 * <ul>
 * <li>ChromatiCraft, Chromastone: its handler for held Tinkers tools repairs a Chromastone tool while held and not mining (one point per
 * Chromastone part, a quarter of the ticks) and gives it maxed Lapis (Fortune V and Looting V). Here: Regenerating per part and Prosperous 3.</li>
 * </ul>
 */
final class SourceSpecials {
    private SourceSpecials() {}

    static void apply(Map<String, String> traits, JsonObject effects) {
        String source = traits == null ? null : traits.get("source");
        if ("Chromastone".equalsIgnoreCase(source) && present("ChromatiCraft")) {
            effects.addProperty(OwnEffects.REGENERATING, 1);
            effects.addProperty(OwnEffects.PROSPEROUS, 3);
        }
    }

    private static boolean present(String legacyId) {
        try {
            return LegacyApi.isLoaded(legacyId);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }
}
