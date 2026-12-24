package org.kylebeep.legacyconnector.extras.legacy;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The names a 1.7.10 fluid may have in 1.12.2, best guess first. Its own class so it loads without the game (its unit test). */
public final class FluidNames {
    /** Tinkers' fluids that have another name in 1.12.2 ({@code TinkerFluids}). Alumite and glue have no 1.12.2 fluid. */
    private static final Map<String, String> RENAMED = Map.of("aluminumbrass.molten", "alubrass", "stone.seared", "stone", "slime.blue", "blueslime");

    private FluidNames() {}

    /** A machine mod's fluid: its own name, that name with underscores ({@code vapor.of.levity} -> {@code vapor_of_levity}), the metal's name. */
    public static List<String> machine(String name) {
        Set<String> out = new LinkedHashSet<>();
        out.add(name);
        out.add(name.replace('.', '_'));
        out.add(name.replaceFirst("\\.molten$", ""));
        return List.copyOf(out);
    }

    /** A smeltery fluid: the metal's name first ({@code iron.molten} is {@code iron}, {@code bloodMolten} {@code blood}), its own name last. */
    public static List<String> smeltery(String name) {
        Set<String> out = new LinkedHashSet<>();
        String renamed = RENAMED.get(name);
        if (renamed != null) out.add(renamed);
        String metal = name.replaceFirst("(?i)\\.?(molten)$|\\.liquid$", "");
        if (!metal.isEmpty()) out.add(metal);
        out.add(name);
        return List.copyOf(out);
    }
}
