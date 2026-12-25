package org.kylepitcock.legacyconnector.extras.patching;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Extras' switches as the class patchers see them: they run in Legacy Connector's loader, before NeoForge loads any config, so they read the
 * config file as it is on disk when the game starts (JDK only: this package runs in the loader's class loader).
 */
public final class ExtrasSwitch {
    public static final String CONFIG = "legacyconnector_extras-common.toml";

    private ExtrasSwitch() {}

    /** False when the file turns Extras ({@code enabled}) or the feature ({@code [features] <key>}) off; true when it is missing or unreadable. */
    public static boolean enabled(Path config, String featureKey) {
        List<String> lines;
        try {
            lines = Files.readAllLines(config, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return true;
        }
        String section = "";
        for (String raw : lines) {
            String line = raw.strip();
            int hash = line.indexOf('#');
            if (hash >= 0) line = line.substring(0, hash).strip();
            if (line.isEmpty()) continue;
            if (line.startsWith("[")) {
                section = line.replace("[", "").replace("]", "").strip();
                continue;
            }
            int eq = line.indexOf('=');
            if (eq < 0) continue;
            String key = line.substring(0, eq).strip();
            boolean off = line.substring(eq + 1).strip().equalsIgnoreCase("false");
            if (off && section.isEmpty() && key.equals("enabled")) return false;
            if (off && section.equals("features") && key.equals(featureKey)) return false;
        }
        return true;
    }
}
