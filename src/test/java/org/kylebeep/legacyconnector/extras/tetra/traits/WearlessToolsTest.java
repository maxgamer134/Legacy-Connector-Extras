package org.kylebeep.legacyconnector.extras.tetra.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Never-breaking tools settle in reach, ordinary ones as before, and wear traits follow the uses Tetra counts. */
class WearlessToolsTest {
    @Test
    void settlingCountsDurabilityUpToTheCap() {
        assertEquals(100_000, WearlessTools.settleDurability(100_000), "feature off: Tetra's own limit");
        WearlessTools.install();
        assertEquals(2_500, WearlessTools.settleDurability(100_000));
        assertEquals(2_031, WearlessTools.settleDurability(2_031), "netherite settles as in Tetra");
    }

    @Test
    void wearTraitsFollowTetrasOwnCount() {
        assertEquals(0, WearlessTools.uses(400, 400, false), "fresh or just honed");
        assertEquals(150, WearlessTools.uses(400, 250, false));
        assertEquals(400, WearlessTools.uses(400, -3, true), "ready to be honed");
        assertEquals(0, WearlessTools.uses(300, 400, false), "a cheaper part lowered the limit");
        assertEquals(150, WearlessTools.wear(150, 0), "no damage needed");
        assertEquals(0, WearlessTools.wear(0, 900), "the count wins over the damage");
        assertEquals(900, WearlessTools.wear(-1, 900), "Tetra counts nothing: the damage");
    }
}
