package org.kylebeep.legacyconnector.extras.witchery;

import java.util.List;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;

/** Witchery's town walls go over hills, in longer level pieces. See {@link GentleTownWall} and {@code patch.TownWallPatcher}. */
public final class GentleTownWallFeature implements ExtrasFeature {
    @Override
    public String key() {
        return "witchery_gentle_town_wall";
    }

    @Override
    public String description() {
        return "The wall around Witchery's villages goes over hills and across the mouths of caves instead of stopping at them. Its top takes the "
                + "straightest way over the land that leaves the wall 6 to 12 blocks high (at least the mod's 9 at the gates). Flat land gets the mod's own wall, "
                + "and walls that stand already do not change. A change re-translates Witchery.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("witchery");
    }
}
