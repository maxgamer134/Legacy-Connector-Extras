package org.kylebeep.legacyconnector.extras.tetra;

import java.util.Optional;
import org.kylebeep.legacyconnector.api.LegacyApi;

/**
 * Tetra's classes by name. Tetra has no NeoForge 1.21.1 build; it runs as a Forge 1.20.1 mod that Legacy Connector remaps in place, so its
 * classes are found through the addon API ({@link LegacyApi#classOf}); a native Tetra (should one appear) is found by its own class loader.
 * Nothing here links against Tetra, so every caller loads with or without it.
 */
public final class TetraClasses {
    private TetraClasses() {}

    public static Optional<Class<?>> find(String name) {
        try {
            Optional<Class<?>> legacy = LegacyApi.classOf("tetra", name);
            if (legacy.isPresent()) return legacy;
        } catch (RuntimeException | LinkageError ignored) {
            // an older Legacy Connector without the mod: try the plain way
        }
        try {
            return Optional.of(Class.forName(name, false, Thread.currentThread().getContextClassLoader()));
        } catch (ClassNotFoundException | LinkageError e) {
            return Optional.empty();
        }
    }
}
