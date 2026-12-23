package org.kylebeep.legacyconnector.extras;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Every mixin class is listed in the mixin config (a forgotten one never applies), and the config is declared in neoforge.mods.toml. */
class MixinConfigTest {
    private static final Path DIR = Path.of("src/main/java/org/kylebeep/legacyconnector/extras/mixin");

    @Test
    void configListsEveryMixin() throws IOException {
        JsonObject config = JsonParser.parseString(Files.readString(Path.of("src/main/resources/legacyconnector_extras.mixins.json"))).getAsJsonObject();
        assertEquals("org.kylebeep.legacyconnector.extras.mixin", config.get("package").getAsString());
        Set<String> listed = new TreeSet<>();
        for (String side : new String[] {"mixins", "client", "server"}) {
            if (!config.has(side)) continue;
            for (JsonElement e : config.getAsJsonArray(side)) assertTrue(listed.add(e.getAsString()), "listed twice: " + e.getAsString());
        }
        Set<String> classes = new TreeSet<>();
        try (Stream<Path> files = Files.walk(DIR)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                classes.add(DIR.relativize(p).toString().replace('\\', '.').replace('/', '.').replaceAll("\\.java$", ""));
            }
        }
        assertEquals(classes, listed, "mixin classes and legacyconnector_extras.mixins.json differ");
        assertTrue(Files.readString(Path.of("src/main/resources/META-INF/neoforge.mods.toml")).contains("config = \"legacyconnector_extras.mixins.json\""),
                "neoforge.mods.toml must declare the mixin config");
    }
}
