package org.kylebeep.legacyconnector.extras.chromaticraft;

import java.util.List;
import net.neoforged.neoforge.common.NeoForge;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;

/** ChromatiCraft's cave crystals grow on every surface. See {@link CaveCrystals} and {@code patch.CaveCrystalPatcher}. */
public final class CaveCrystalFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "chromaticraft_cave_crystals_anywhere";
    }

    @Override
    public String description() {
        return "ChromatiCraft's cave crystals also grow from the walls and ceilings of caves, not only from the floor, and a crystal placed by hand grows "
                + "from the surface it is placed on. The mod makes as many tries in a chunk as before, but more of them find a place, so there are more "
                + "crystals in new land. A change re-translates ChromatiCraft.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("ChromatiCraft");
    }

    @Override
    public void commonSetup() {
        CrystalSurfaces.listen(NeoForge.EVENT_BUS);
    }
}
