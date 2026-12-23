/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/thermalexpansion/Pulverizer1710, through LegacyAccess.
 */
package org.kylebeep.legacyconnector.extras.machines;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyAccess;

/**
 * Thermal Expansion 1.7.10's Pulverizer as a {@link Crushing} machine, through its own {@code PulverizerManager} API (the one its IMC messages and
 * add-ons use). Ore-like recipes (more than one output) cost its default energy, the rest 60 % of it, as TE's own ingot -> dust recipes do.
 */
final class ThermalPulverizer implements Crushing.Machine {
    private static final String MANAGER = "cofh.thermalexpansion.util.crafting.PulverizerManager";

    private static Class<?> manager() {
        return Stacks1710.cls("ThermalExpansion", MANAGER);
    }

    @Override
    public String name() {
        return "Thermal Expansion Pulverizer";
    }

    @Override
    public boolean available() {
        return manager() != null;
    }

    @Override
    public List<Crushing.Recipe> recipes() {
        List<Crushing.Recipe> out = new ArrayList<>();
        for (Object r : (Object[]) LegacyAccess.invokeStatic(manager(), "getRecipeList")) {
            ItemStack in = Stacks1710.modern(LegacyAccess.invoke(r, "getInput"));
            ItemStack main = Stacks1710.modern(LegacyAccess.invoke(r, "getPrimaryOutput"));
            ItemStack second = Stacks1710.modern(LegacyAccess.invoke(r, "getSecondaryOutput"));
            int chance = second.isEmpty() ? 0 : ((Number) LegacyAccess.invoke(r, "getSecondaryOutputChance")).intValue();
            out.add(new Crushing.Recipe(in, main, second, chance, name()));
        }
        return out;
    }

    @Override
    public boolean accepts(ItemStack input) {
        try {
            return Boolean.TRUE.equals(LegacyAccess.invokeStatic(manager(), "recipeExists", Stacks1710.legacy(input)));
        } catch (RuntimeException e) {
            return true; // unknown: never add
        }
    }

    @Override
    public boolean add(Crushing.Recipe r) {
        try {
            int energy = ((Number) LegacyAccess.getStatic(manager(), "DEFAULT_ENERGY")).intValue();
            if (r.output().getCount() <= 1) energy = energy * 6 / 10;
            Object ok = r.secondary().isEmpty()
                    ? LegacyAccess.invokeStatic(manager(), "addRecipe", energy, Stacks1710.legacy(r.input()), Stacks1710.legacy(r.output()))
                    : LegacyAccess.invokeStatic(manager(), "addRecipe", energy, Stacks1710.legacy(r.input()), Stacks1710.legacy(r.output()),
                            Stacks1710.legacy(r.secondary()), Math.max(1, Math.min(100, r.chance())));
            return Boolean.TRUE.equals(ok);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
