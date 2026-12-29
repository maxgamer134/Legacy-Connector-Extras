package org.kylebeep.legacyconnector.extras.ores;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
            OreShapes.Ore found = OreShapes.read(ore(rock), List.of(STONE, DEEPSLATE), List::of);
            assertEquals(41, found.colours().length);
            assertEquals(rock == STONE, found.stone());
            assertArrayEquals(rock, found.rock());
            assertNull(found.shape(), "goes by the kind of ore");
            assertEquals(DARK, found.colours()[0]);
            assertEquals(BRIGHT, found.colours()[40]);
        }
        assertNull(OreShapes.read(ore(new int[256]), List.of(STONE), List::of).rock(), "drawn over the rock by another pass");
        OreShapes.Ore marble = OreShapes.read(ore(rock(200, 205, 215, 220)), List.of(STONE, DEEPSLATE), List::of);
        assertFalse(marble.stone());
        for (int p : marble.rock()) assertTrue((p & 255) >= 200, "the mod's rock without the ore");
    }

    @Test
    void anOreTheModDrewItselfStays() {
        int[] lumps = STONE.clone();
        for (int y = 2; y < 8; y++) for (int x = 2; x < 8; x++) lumps[y * 16 + x] = x < 5 ? DARK : BRIGHT;
        assertNull(OreShapes.read(lumps, List.of(STONE), List::of));
        assertNull(OreShapes.read(STONE, List.of(STONE), List::of), "no ore at all");
        assertNull(OreShapes.read(new int[256], List.of(STONE), List::of));
    }

    @Test
    void aPatternMovedByAPixelOrWithAShadowIsFound() {
        int[] pattern = ore(new int[256]), moved = STONE.clone(), rock = rock(60, 70, 80, 90), shadow = ore(rock);
        for (int i = 0; i < 255; i++) if (pattern[i] != 0) moved[i + 1] = pattern[i];
        assertEquals(41, OreShapes.read(moved, List.of(STONE), List::of).colours().length);
        for (int i = 16; i < 256; i++) if (pattern[i - 16] != 0 && pattern[i] == 0) shadow[i] = 0xFF101510;
        OreShapes.Ore found = OreShapes.read(shadow, List.of(STONE), () -> List.of(DEEPSLATE, rock));
        assertEquals(41, found.colours().length);
        assertArrayEquals(rock, found.rock(), "the mod's own rock, without the shadow");
        for (int i = 16; i < 256; i++) if (pattern[i - 16] != 0 && pattern[i] == 0) shadow[i] = pattern[i - 16];
        assertNull(OreShapes.read(shadow, List.of(STONE), () -> List.of(rock)), "larger spots of ore, no shadow: the mod drew it itself");
    }

    @Test
    void aMirroredOrTurnedPatternIsFound() {
        int[] pattern = ore(new int[256]), mirrored = STONE.clone(), turned = STONE.clone();
        for (int i = 0; i < 256; i++) {
            if (pattern[i] == 0) continue;
            mirrored[i / 16 * 16 + 15 - i % 16] = pattern[i];
            turned[i % 16 * 16 + i / 16] = pattern[i];
        }
        assertEquals(41, OreShapes.read(mirrored, List.of(STONE), List::of).colours().length);
        assertEquals(41, OreShapes.read(turned, List.of(STONE), List::of).colours().length);
    }

    @Test
    void theColoursOfARainbowKeepTheirPlaces() {
        int[] rainbow = STONE.clone(), pattern = ore(new int[256]);
        int[] hues = {0xFFE04040, 0xFFE0E040, 0xFF40E040, 0xFF40E0E0, 0xFF4040E0, 0xFFE040E0};
        for (int i = 0; i < 256; i++) if (pattern[i] != 0) rainbow[i] = hues[i / 16 * 6 / 16];
        int[] drawn = OreShapes.draw(OreShapes.read(rainbow, List.of(STONE), List::of), shape());
        assertEquals(hues[1], drawn[4 * 16 + 4]);
        assertEquals(hues[1], drawn[4 * 16 + 7]);
    }

    @Test
    void theShadingInTheStoneIsNoColourOfTheOre() {
        int[] shaded = ore(STONE);
        for (int x = 2; x < 9; x++) shaded[15 * 16 + x] = 0xFF6E6E6E;
        assertEquals(41, OreShapes.read(shaded, List.of(STONE), List::of).colours().length);
    }

    @Test
    void theOreTakesTheOtherPatternInItsColours() {
        OreShapes.Shape shape = shape();
        assertEquals(24, shape.pixels().length, "the shadow in the stone is no ore");
        int[] drawn = OreShapes.draw(OreShapes.read(ore(STONE), List.of(STONE), List::of), shape);
        assertEquals(DARK, drawn[4 * 16 + 2]);
        assertEquals(MID, drawn[4 * 16 + 4]);
        assertEquals(BRIGHT, drawn[4 * 16 + 7]);
        assertEquals(0xFF5C5C5C, drawn[8 * 16 + 3], "stone is shaded as around the game's ore");
        assertEquals(STONE[5], drawn[5]);
        assertEquals(0, OreShapes.draw(OreShapes.read(ore(new int[256]), List.of(STONE), List::of), shape)[0]);
        assertEquals(DEEPSLATE[8 * 16 + 3], OreShapes.draw(OreShapes.read(ore(DEEPSLATE), List.of(STONE, DEEPSLATE), List::of), shape)[8 * 16 + 3]);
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
        for (String beside : List.of("ore/tier_1_underlay", "ore/geodestone/8", "ores/uranium/uraniumBlock", "ore_slag")) assertFalse(OreShapes.isOre(beside), beside);
    }
}
