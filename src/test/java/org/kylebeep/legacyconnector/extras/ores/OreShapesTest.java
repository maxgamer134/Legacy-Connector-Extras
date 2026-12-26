package org.kylebeep.legacyconnector.extras.ores;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class OreShapesTest {
    private static final int DARK = 0xFF803010, MID = 0xFFC06020, BRIGHT = 0xFFFFA040;
    private static final String OLD = """
            ................
            ......##........
            ....#.......##..
            .......##.......
            ................
            .....##...##....
            ...#####..##....
            ................
            .##.....##......
            .......####.....
            ....#...........
            ...........##...
            ........######..
            ..####...##.....
            ................
            ................
            """;

    private static int[] rock(int... greys) {
        int[] out = new int[256];
        for (int i = 0; i < 256; i++) out[i] = 0xFF000000 | greys[i * 7 % greys.length] * 0x010101;
        return out;
    }

    private static final int[] STONE = rock(104, 116, 127, 143), DEEPSLATE = rock(47, 61, 80, 100);

    /** The old pattern in three colours over a background. */
    private static int[] ore(int[] background) {
        int[] out = background.clone();
        String rows = OLD.replace("\n", "");
        for (int i = 0, n = 0; i < 256; i++) if (rows.charAt(i) == '#') out[i] = new int[] {DARK, MID, BRIGHT}[n++ % 3];
        return out;
    }

    /** Four rows of ore, darker to the left, in stone with a shadow below. */
    private static OreShapes.Shape shape() {
        int[] t = STONE.clone();
        for (int y = 4; y < 8; y++) for (int x = 2; x < 8; x++) t[y * 16 + x] = x < 4 ? 0xFF202020 : x < 6 ? 0xFF404040 : 0xFFFFFFFF;
        for (int x = 2; x < 8; x++) t[8 * 16 + x] = 0xFF5C5C5C;
        return OreShapes.shapeOf(t);
    }

    @Test
    void theOldPatternIsFoundInEveryRock() {
        for (int[] rock : List.of(STONE, DEEPSLATE)) {
            OreShapes.Ore found = OreShapes.read(ore(rock), List.of(STONE, DEEPSLATE));
            assertNotNull(found);
            assertEquals(41, found.colours().length);
            assertEquals(rock == STONE ? 0 : 1, found.host());
            assertEquals(DARK, found.colours()[0]);
            assertEquals(BRIGHT, found.colours()[40]);
        }
        assertEquals(-1, OreShapes.read(ore(new int[256]), List.of(STONE)).host(), "drawn over the rock by another pass");
    }

    @Test
    void otherPicturesStay() {
        int[] own = STONE.clone();
        for (int i = 60; i < 120; i++) own[i] = MID;
        assertNull(OreShapes.read(own, List.of(STONE)), "a pattern of the mod's own");
        assertNull(OreShapes.read(STONE, List.of(STONE)), "no ore at all");
        assertNull(OreShapes.read(ore(rock(20, 30, 40)), List.of(STONE)), "a rock of the mod's own");
    }

    @Test
    void theOreTakesTheOtherPatternInItsColours() {
        OreShapes.Shape shape = shape();
        assertEquals(24, shape.pixels().length, "the shadow in the stone is no ore");
        OreShapes.Ore found = OreShapes.read(ore(STONE), List.of(STONE));
        int[] drawn = OreShapes.draw(found, shape, STONE, true);
        assertEquals(DARK, drawn[4 * 16 + 2]);
        assertEquals(MID, drawn[4 * 16 + 4]);
        assertEquals(BRIGHT, drawn[4 * 16 + 7]);
        assertEquals(0xFF5C5C5C, drawn[8 * 16 + 3], "stone is shaded as around the game's ore");
        assertEquals(STONE[5], drawn[5]);
        int[] clear = OreShapes.draw(found, shape, null, false);
        assertEquals(0, clear[0]);
        assertEquals(DEEPSLATE[8 * 16 + 3], OreShapes.draw(found, shape, DEEPSLATE, false)[8 * 16 + 3]);
        assertArrayEquals(ore(STONE), ore(STONE));
    }

    @Test
    void oneKindIsTheSameInEveryMod() {
        for (String name : List.of("Ore_Tin", "ore/tin_ore", "tinOre", "oreTin", "tinore", "ore_tin_deepslate", "ore/ore_tin_overlay", "oretin")) assertEquals("tin", OreShapes.kind(name), name);
        assertEquals("dark_iron", OreShapes.kind("oreDarkIron"));
        assertEquals("3.", OreShapes.kind("ore_3"));
        assertEquals("copper", OreShapes.shape("copper"));
        assertEquals(OreShapes.shape("tin"), OreShapes.shape(OreShapes.kind("ore/Ore_Tin")));
    }

    @Test
    void theKindsAreSpreadOverThePatterns() {
        Map<String, Long> count = Stream.of("tin", "lead", "silver", "nickel", "aluminum", "platinum", "uranium", "zinc", "titanium", "tungsten", "cobalt", "ardite", "osmium", "apatite",
                "sulfur", "ruby", "sapphire", "peridot", "amber", "cinnabar", "certus_quartz", "bauxite", "galena", "magnesium").map(OreShapes::shape)
                .collect(Collectors.groupingBy(s -> s, HashMap::new, Collectors.counting()));
        assertTrue(count.size() >= 6 && count.values().stream().allMatch(n -> n <= 7), count.toString());
    }

    @Test
    void onlyOresByName() {
        assertTrue(OreShapes.isOre("ore/copper") && OreShapes.isOre("copperore") && OreShapes.isOre("oreCopper"));
        assertFalse(OreShapes.isOre("reactor_core") || OreShapes.isOre("bookstore"));
    }
}
