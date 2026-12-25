package org.kylebeep.legacyconnector.extras.machines;

import org.kylebeep.legacyconnector.extras.ExtrasFeature;

/**
 * Shared machine recipes: every crusher (Thermal Expansion's Pulverizer, RotaryCraft's Grinder) learns what the others crush, and every alloy
 * maker (Thermal Expansion's Induction Smelter) the alloys the others make, with its own mod's items as outputs; ore processing stays each mod's
 * own. Does nothing without at least one of those machines.
 *
 * <p>Carried over from maxgamer134's Legacy Connector fork (MIT): {@code compat/machines} ({@code Crushing}, {@code Alloying}, {@code OwnItems}),
 * {@code thermalexpansion/Pulverizer1710}, {@code InductionSmelter1710}, {@code OwnOreRules1710}, {@code rotarycraft/Grinder1710}. Needs Legacy
 * Connector's addon API 0.4 (the ore dictionary view). The fork's Ender IO and Tinkers smeltery machines are not part of it (they need version twins).
 */
public final class MachineRecipesFeature implements ExtrasFeature {
    @Override
    public String key() {
        return MachineHub.KEY;
    }

    @Override
    public String description() {
        return "Legacy crushers and alloy smelters (Thermal Expansion, RotaryCraft) learn each other's recipes, with their own mod's items as outputs.";
    }

    @Override
    public void onLegacyLoadComplete() {
        MachineHub.run();
    }
}
