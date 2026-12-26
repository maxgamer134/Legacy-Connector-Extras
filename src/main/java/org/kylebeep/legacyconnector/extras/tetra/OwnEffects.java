/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): the effect keys of its TetraTraits and EnergizedTools.
 */
package org.kylebeep.legacyconnector.extras.tetra;

import java.util.List;

/**
 * The Tetra effect keys Extras adds (feature {@code tetra_traits}, code in {@code tetra.traits}). Materials carry them only while that feature is on;
 * Tetra adds up the levels of every part made of the material, and the feature's event listeners read them back.
 */
public final class OwnEffects {
    public static final String FROSTBITE = "frostbite";
    public static final String IRRADIATED = "irradiated";
    public static final String SMITING = "smiting";
    public static final String VAMPIRIC = "vampiric";
    public static final String JAGGED = "jagged";
    public static final String STONEBOUND = "stonebound";
    public static final String REGENERATING = "regenerating";
    public static final String PROSPEROUS = "prosperous";
    public static final String ENERGIZED = "energized";
    /** Read by the feature {@code betweenlands_tools}: the tool is not weakened in The Betweenlands. */
    public static final String MIREBOUND = "mirebound";

    /** All of them, in tooltip order. */
    public static final List<String> ALL = List.of(FROSTBITE, IRRADIATED, SMITING, VAMPIRIC, JAGGED, STONEBOUND, REGENERATING, PROSPEROUS, ENERGIZED, MIREBOUND);

    /** Lang key of the energy tooltip line ("Energy: %s / %s FE"). */
    public static final String ENERGY_LINE = "legacyconnector_extras.tetra.energy";

    /** Name and tooltip of each effect (Tetra's stat names: {@code tetra.stats.<key>} and {@code .tooltip}). */
    static final String[][] NAMES = {
            {FROSTBITE, "Frostbite", "Slows what it strikes"},
            {IRRADIATED, "Irradiated", "Withers what it strikes"},
            {SMITING, "Smiting", "Extra damage to the undead"},
            {VAMPIRIC, "Vampiric", "Heals the wielder a share of the damage dealt"},
            {JAGGED, "Jagged", "Hits harder but mines slower the more worn it is"},
            {STONEBOUND, "Stonebound", "Mines faster but hits softer the more worn it is"},
            {REGENERATING, "Regenerating", "Repairs itself while held"},
            {PROSPEROUS, "Prosperous", "Fortune for the blocks it breaks and Looting for the mobs it kills"},
            {ENERGIZED, "Energized", "Holds Forge Energy and spends it instead of durability while charged"},
            {MIREBOUND, "Mirebound", "Keeps its full strength in The Betweenlands"}};

    private OwnEffects() {}
}
