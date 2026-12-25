package org.kylebeep.legacyconnector.extras;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.kylebeep.legacyconnector.api.loader.LegacyClassPatcher;

/** Legacy Connector finds the class patchers by the service file's name: a file left behind by a package rename turns them off silently. */
class ServiceFilesTest {
    @Test
    void classPatchersAreDeclaredUnderTheApisName() throws IOException {
        Path file = Path.of("src/main/resources/META-INF/services").resolve(LegacyClassPatcher.class.getName());
        assertTrue(Files.isRegularFile(file), "missing " + file);
        for (String line : Files.readAllLines(file)) {
            if (line.isBlank() || line.startsWith("#")) continue;
            assertTrue(Files.isRegularFile(Path.of("src/main/java", line.trim().replace('.', '/') + ".java")), "no such patcher: " + line);
        }
    }
}
