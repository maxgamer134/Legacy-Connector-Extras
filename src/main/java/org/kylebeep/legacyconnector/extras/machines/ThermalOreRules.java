/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/thermalexpansion/OwnOreRules1710, through LegacyAccess.
 */
package org.kylebeep.legacyconnector.extras.machines;

import java.util.List;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.api.LegacyOreDictionary;
import org.kylebeep.legacyconnector.api.LegacyVersion;
import org.slf4j.LoggerFactory;

/**
 * Thermal Expansion 1.7.10's own ore rules for every ore of the pack. TE runs its default ore dictionary recipes over every {@code ore<X>} and
 * {@code dust<X>} name when it loads its recipes (Pulverizer: ore -> 2 dust, ingot -> dust; Induction Smelter: ore + sand -> ingots), so an ore
 * registered later than that pass got none. Once every legacy mod has loaded, the same TE methods run again over the names; recipes TE already has
 * are kept (its adds refuse a duplicate).
 */
final class ThermalOreRules {
    private static final String[] MANAGERS = {
        "cofh.thermalexpansion.util.crafting.PulverizerManager",
        "cofh.thermalexpansion.util.crafting.SmelterManager",
    };

    private ThermalOreRules() {}

    static void apply() {
        List<String> names;
        try {
            names = LegacyOreDictionary.names(LegacyVersion.V1_7_10);
        } catch (RuntimeException | LinkageError e) {
            return;
        }
        for (String manager : MANAGERS) {
            Class<?> c = Stacks1710.cls("ThermalExpansion", manager);
            if (c == null) continue; // TE not installed
            boolean pulverizer = manager.endsWith("PulverizerManager");
            int ran = 0;
            for (String name : names) {
                String type = name.startsWith("ore") ? name.substring(3) : pulverizer && name.startsWith("dust") ? name.substring(4) : null;
                if (type == null || type.isEmpty() || !Character.isUpperCase(type.charAt(0))) continue;
                try {
                    LegacyAccess.invokeStatic(c, "addDefaultOreDictionaryRecipe", type);
                    ran++;
                } catch (RuntimeException | LinkageError e) {
                    // TE refused this name
                }
            }
            LoggerFactory.getLogger("LegacyConnectorExtras/Crushing").debug("{}: own ore rules run over {} ore dictionary names", manager, ran);
        }
    }
}
