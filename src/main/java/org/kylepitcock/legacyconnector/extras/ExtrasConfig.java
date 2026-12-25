package org.kylepitcock.legacyconnector.extras;

import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The config file {@code legacyconnector_extras-common.toml}: a master switch and one switch per feature, built from {@link Features#ALL}. */
public final class ExtrasConfig {
    public static final ModConfigSpec SPEC;
    /** Master switch: off leaves the game exactly as without Extras (needs a restart). */
    public static final ModConfigSpec.BooleanValue MASTER;
    private static final Map<String, ModConfigSpec.BooleanValue> FEATURES = new LinkedHashMap<>();

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        MASTER = b.comment("Master switch. false: Extras does nothing and the game is exactly as without it. Needs a game restart.")
                .define("enabled", true);
        b.push("features");
        for (ExtrasFeature f : Features.ALL) {
            String restart = f.needsRestart() ? " Needs a game restart." : "";
            String mods = f.requiredMods().isEmpty() ? "" : " Only active when these mods are installed: " + String.join(", ", f.requiredMods()) + ".";
            FEATURES.put(f.key(), b.comment(f.description() + mods + restart).define(f.key(), f.defaultEnabled()));
        }
        b.pop();
        b.push("options");
        for (ExtrasFeature f : Features.ALL) {
            b.push(f.key());
            f.defineOptions(b);
            b.pop();
        }
        b.pop();
        SPEC = b.build();
    }

    private ExtrasConfig() {}

    /**
     * A boolean option of a feature ({@code options.<feature>.<name>}), or {@code fallback} before the config is loaded (legacy mods' static
     * initializers can run that early) or when the option does not exist.
     */
    public static boolean option(String feature, String name, boolean fallback) {
        try {
            Object v = SPEC.getValues().get(java.util.List.of("options", feature, name));
            return v instanceof ModConfigSpec.BooleanValue bool ? bool.get() : fallback;
        } catch (IllegalStateException e) {
            return fallback;
        }
    }

    /** The feature's own switch (not the master switch, not the required mods: see {@link Features#active}). */
    public static boolean enabled(ExtrasFeature feature) {
        ModConfigSpec.BooleanValue v = FEATURES.get(feature.key());
        return v != null && v.get();
    }
}
