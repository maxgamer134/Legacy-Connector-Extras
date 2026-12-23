package org.kylebeep.legacyconnector.extras;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Keeps feature classes, config keys and the README table in step: a feature cannot exist without its switch and its README row. */
class FeatureRegistryTest {
    private static final Pattern ROW = Pattern.compile("^\\|\\s*`([a-z0-9_]+)`\\s*\\|.*\\|\\s*(on|off)\\s*\\|\\s*$");

    @Test
    void keysAreUniqueAndWellFormed() {
        Set<String> seen = new HashSet<>();
        for (ExtrasFeature f : Features.ALL) {
            assertTrue(f.key().matches("[a-z][a-z0-9_]*"), "bad key " + f.key());
            assertTrue(seen.add(f.key()), "duplicate key " + f.key());
            assertTrue(!f.description().isBlank(), "no description for " + f.key());
        }
    }

    /** The config spec is built from Features.ALL (one define per feature in a loop); a hand-written key beside it would escape this test. */
    @Test
    void configIsBuiltFromTheRegistryOnly() throws IOException {
        String src = Files.readString(Path.of("src/main/java/org/kylebeep/legacyconnector/extras/ExtrasConfig.java"));
        assertTrue(src.contains("for (ExtrasFeature f : Features.ALL)"), "ExtrasConfig must define the feature switches from Features.ALL");
        assertEquals(2, src.split("\\.define\\(", -1).length - 1, "ExtrasConfig may define only the master switch and the per-feature loop");
        assertTrue(src.contains("define(\"enabled\""), "master switch `enabled` missing");
    }

    @Test
    void everyFeatureClassIsRegistered() throws IOException {
        Path root = Path.of("src/main/java");
        Set<String> registered = Features.ALL.stream().map(f -> f.getClass().getSimpleName()).collect(Collectors.toSet());
        try (Stream<Path> files = Files.walk(root)) {
            for (Path p : files.filter(x -> x.toString().endsWith(".java")).toList()) {
                String src = Files.readString(p);
                Matcher m = Pattern.compile("(?:class|record|enum)\\s+(\\w+)[^{]*\\bimplements\\b[^{]*\\bExtrasFeature\\b").matcher(src);
                while (m.find()) {
                    assertTrue(registered.contains(m.group(1)), m.group(1) + " implements ExtrasFeature but is not in Features.ALL (no config key)");
                }
            }
        }
    }

    @Test
    void readmeTableMatchesTheRegistry() throws IOException {
        String readme = Files.readString(Path.of("README.md"));
        int start = readme.indexOf("<!-- features:start -->");
        int end = readme.indexOf("<!-- features:end -->");
        assertTrue(start >= 0 && end > start, "README needs the features:start / features:end markers around the feature table");
        Map<String, String> rows = new LinkedHashMap<>();
        for (String line : readme.substring(start, end).split("\\R")) {
            Matcher m = ROW.matcher(line.trim());
            if (m.matches()) rows.put(m.group(1), m.group(2));
        }
        assertEquals(Features.ALL.stream().map(ExtrasFeature::key).collect(Collectors.toCollection(java.util.TreeSet::new)),
                new java.util.TreeSet<>(rows.keySet()), "README feature table and Features.ALL differ");
        for (ExtrasFeature f : Features.ALL) {
            assertEquals(f.defaultEnabled() ? "on" : "off", rows.get(f.key()), "README default of " + f.key());
        }
    }

    @Test
    void readmeNamesTheMasterSwitch() throws IOException {
        List<String> lines = Files.readAllLines(Path.of("README.md"));
        assertTrue(lines.stream().anyMatch(l -> l.contains("`enabled`")), "README must document the master switch `enabled`");
    }
}
