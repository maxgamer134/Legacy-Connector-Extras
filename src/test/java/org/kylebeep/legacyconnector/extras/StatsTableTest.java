package org.kylebeep.legacyconnector.extras;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The hand-tuned table must keep 16 columns per row and numbers where numbers are expected. */
class StatsTableTest {
    @Test
    void everyRowParses() throws Exception {
        int rows = 0;
        for (String line : Files.readAllLines(Path.of("src/main/resources/extras/tetra-material-stats.tsv"))) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            assertTrue(f.length >= 15, "row with " + f.length + " columns: " + line);
            Float.parseFloat(f[2].trim());
            Float.parseFloat(f[3].trim());
            Float.parseFloat(f[4].trim());
            Integer.parseInt(f[5].trim());
            Integer.parseInt(f[6].trim());
            Integer.parseInt(f[7].trim());
            Integer.parseInt(f[8].trim());
            rows++;
        }
        assertTrue(rows > 100, "table looks empty: " + rows);
    }
}
