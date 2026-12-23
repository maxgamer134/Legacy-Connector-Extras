/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/tetra/TetraModelTypes.
 */
package org.kylebeep.legacyconnector.extras.tetra;

import com.google.gson.JsonElement;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.kylebeep.legacyconnector.extras.ExtrasFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The module model type {@code static} of older Tetra data, which add-ons still ship (Tetranomicon's scale wraps). Current Tetra names that model
 * (a texture at {@code location}, tinted) {@code tetra:grid_texture}, its default; it no longer knows {@code static}, and the whole improvement data
 * of such an add-on failed to load. Here {@code static} reads as the current model. Tetra's model registry is reached by name.
 */
public final class TetraModelTypesFeature implements ExtrasFeature {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/Tetra");
    static final String LEGACY = "static";
    static final String CURRENT = "tetra:grid_texture";

    @Override
    public String key() {
        return "tetra_legacy_model_type";
    }

    @Override
    public String description() {
        return "Lets Tetra read the older module model type \"static\" that some Tetra add-ons' data still uses, so their parts load.";
    }

    @Override
    public List<String> requiredMods() {
        return List.of("tetra");
    }

    @Override
    @SuppressWarnings("unchecked")
    public void commonSetup() {
        try {
            Class<?> registry = TetraClasses.find("se.mickelus.tetra.module.model.ModuleModelRegistry").orElse(null);
            if (registry == null) return;
            Field field = registry.getDeclaredField("deserializers");
            field.setAccessible(true);
            Map<String, Function<JsonElement, ?>> deserializers = (Map<String, Function<JsonElement, ?>>) field.get(null);
            if (deserializers.containsKey(LEGACY) || !deserializers.containsKey(CURRENT)) return;
            Method register = registry.getMethod("register", String.class, Function.class);
            register.invoke(null, LEGACY, (Function<JsonElement, Object>) json -> deserializers.get(CURRENT).apply(asCurrent(json)));
            LOG.info("Tetra module model type \"{}\" (older Tetra data) reads as {}", LEGACY, CURRENT);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.warn("Could not add Tetra's older module model type \"{}\": {}", LEGACY, e.toString());
        }
    }

    /** The model JSON with its type renamed to the current one (other values kept). */
    static JsonElement asCurrent(JsonElement json) {
        if (!json.isJsonObject()) return json;
        var copy = json.getAsJsonObject().deepCopy();
        copy.addProperty("type", CURRENT);
        return copy;
    }
}
