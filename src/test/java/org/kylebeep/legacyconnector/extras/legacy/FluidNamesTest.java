package org.kylebeep.legacyconnector.extras.legacy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class FluidNamesTest {
    @Test
    void aMoltenMetalIsFirstTheMetal() {
        assertEquals(List.of("iron", "iron.molten"), FluidNames.smeltery("iron.molten"));
        assertEquals("blood", FluidNames.smeltery("bloodMolten").get(0));
        assertEquals(List.of("molten"), FluidNames.smeltery("molten"));
        assertEquals("alubrass", FluidNames.smeltery("aluminumbrass.molten").get(0));
        assertEquals("stone", FluidNames.smeltery("stone.seared").get(0));
    }

    @Test
    void aMachineFluidKeepsItsNameFirst() {
        assertEquals(List.of("nutrient_distillation"), FluidNames.machine("nutrient_distillation"));
        assertEquals(List.of("vapor.of.levity", "vapor_of_levity"), FluidNames.machine("vapor.of.levity"));
    }
}
