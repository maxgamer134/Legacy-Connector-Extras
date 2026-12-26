package org.kylebeep.legacyconnector.extras.betweenlands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class MireboundTest {
    private static final Set<String> SWAMP = Set.of("weedwood_planks", "betweenstone", "octine");

    @Test
    void onlyToolsMadeWhollyOfSwampMaterialsAreFree() {
        assertTrue(MireboundTetra.allFrom(List.of("basic_blade/betweenstone", "basic_hilt/weedwood_planks"), SWAMP));
        assertFalse(MireboundTetra.allFrom(List.of("basic_blade/netherite", "basic_hilt/weedwood_planks"), SWAMP));
        assertFalse(MireboundTetra.allFrom(List.of(), SWAMP));
    }

    @Test
    void octineAndValoniteAloneCarryIt() throws IOException {
        Set<String> rows = Files.readAllLines(Path.of("src/main/resources/extras/tetra-material-stats.tsv")).stream()
                .filter(l -> !l.startsWith("#") && l.contains("mirebound=")).map(l -> l.split("\t")[0]).collect(Collectors.toSet());
        assertEquals(Set.of("octine", "thebetweenlands:valonite_shard"), rows);
    }
}
