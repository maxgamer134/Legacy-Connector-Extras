package org.kylebeep.legacyconnector.extras.chromaticraft;

import java.util.List;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;

/** ChromatiCraft's pylons also accept the blocks of two block tags. See {@link PylonTag} and {@code patch.PylonTagPatcher}. */
public final class PylonTagFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "chromaticraft_pylon_tag";
    }

    @Override
    public String description() {
        return "ChromatiCraft's crystal pylons also accept the blocks of the tags legacyconnector_extras:chromaticraft_pylon_stone (in place of its "
                + "crystalline stone) and legacyconnector_extras:chromaticraft_pylon_rune (in place of the crystal runes). Both tags are empty: "
                + "a data pack fills them. A change re-translates ChromatiCraft.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("ChromatiCraft");
    }
}
