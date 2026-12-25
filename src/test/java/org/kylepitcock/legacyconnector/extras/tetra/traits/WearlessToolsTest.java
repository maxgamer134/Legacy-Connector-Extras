package org.kylepitcock.legacyconnector.extras.tetra.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Never-breaking tools settle in reach, ordinary ones as before, and wear traits work with durability off. */
class WearlessToolsTest {
    @Test
    void settlingCountsDurabilityUpToTheCap() {
        assertEquals(100_000, WearlessTools.settleDurability(100_000), "feature off: Tetra's own limit");
        WearlessTools.install();
        assertEquals(2_500, WearlessTools.settleDurability(100_000));
        assertEquals(2_031, WearlessTools.settleDurability(2_031), "netherite settles as in Tetra");
    }

    @Test
    void wearTraitsCountAsHalfWornWithoutDurability() {
        assertEquals(300, WearlessTools.wear(true, 300, 1_000));
        assertEquals(0, WearlessTools.wear(true, 0, 1_000));
        assertEquals(500, WearlessTools.wear(false, 0, 1_000));
        assertEquals(0, WearlessTools.wear(false, 0, 0));
    }
}
