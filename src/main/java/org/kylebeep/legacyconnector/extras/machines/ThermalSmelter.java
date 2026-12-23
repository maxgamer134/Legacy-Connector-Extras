/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/thermalexpansion/InductionSmelter1710, through LegacyAccess.
 */
package org.kylebeep.legacyconnector.extras.machines;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyAccess;

/**
 * Thermal Expansion 1.7.10's Induction Smelter as an {@link Alloying} machine ({@code SmelterManager}). Only its alloys are shared: a recipe with a
 * flux input (sand, soul sand: ore smelting) is the smelter's own.
 */
final class ThermalSmelter implements Alloying.Machine {
    private static final String MANAGER = "cofh.thermalexpansion.util.crafting.SmelterManager";

    private static Class<?> manager() {
        return Stacks1710.cls("ThermalExpansion", MANAGER);
    }

    @Override
    public String name() {
        return "Thermal Expansion Induction Smelter";
    }

    @Override
    public boolean available() {
        return manager() != null;
    }

    private static boolean flux(Object legacyStack) {
        return Boolean.TRUE.equals(LegacyAccess.invokeStatic(manager(), "isItemFlux", legacyStack));
    }

    @Override
    public List<Alloying.Alloy> recipes() {
        List<Alloying.Alloy> out = new ArrayList<>();
        for (Object r : (Object[]) LegacyAccess.invokeStatic(manager(), "getRecipeList")) {
            Object a = LegacyAccess.invoke(r, "getPrimaryInput");
            Object b = LegacyAccess.invoke(r, "getSecondaryInput");
            Object result = LegacyAccess.invoke(r, "getPrimaryOutput");
            if (a == null || b == null || result == null || flux(a) || flux(b)) continue;
            out.add(new Alloying.Alloy(List.of(Stacks1710.modern(a), Stacks1710.modern(b)), Stacks1710.modern(result), name()));
        }
        return out;
    }

    @Override
    public boolean accepts(Alloying.Alloy alloy) {
        if (alloy.inputs().size() != 2) return true; // two slots: cannot make it
        try {
            return Boolean.TRUE.equals(LegacyAccess.invokeStatic(manager(), "recipeExists",
                    Stacks1710.legacy(alloy.inputs().get(0)), Stacks1710.legacy(alloy.inputs().get(1))));
        } catch (RuntimeException e) {
            return true;
        }
    }

    @Override
    public boolean add(Alloying.Alloy alloy) {
        try {
            int energy = ((Number) LegacyAccess.getStatic(manager(), "DEFAULT_ENERGY")).intValue();
            return Boolean.TRUE.equals(LegacyAccess.invokeStatic(manager(), "addRecipe", energy, Stacks1710.legacy(alloy.inputs().get(0)),
                    Stacks1710.legacy(alloy.inputs().get(1)), Stacks1710.legacy(alloy.output())));
        } catch (RuntimeException e) {
            return false;
        }
    }
}
