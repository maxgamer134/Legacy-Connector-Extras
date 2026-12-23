/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/rotarycraft/Grinder1710, through LegacyAccess.
 */
package org.kylebeep.legacyconnector.extras.machines;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyAccess;

/**
 * RotaryCraft 1.7.10's Grinder as a {@link Crushing} machine, through {@code RecipesGrinder} (its {@code addAPIRecipe} is the entry add-ons use).
 * The grinder has one output, so a recipe's second output is dropped.
 */
final class RotaryGrinder implements Crushing.Machine {
    private static final String RECIPES = "Reika.RotaryCraft.Auxiliary.RecipeManagers.RecipesGrinder";

    private static Object grinder() {
        Class<?> c = Stacks1710.cls("RotaryCraft", RECIPES);
        return c == null ? null : LegacyAccess.invokeStatic(c, "getRecipes");
    }

    @Override
    public String name() {
        return "RotaryCraft Grinder";
    }

    @Override
    public boolean available() {
        try {
            return grinder() != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override
    public List<Crushing.Recipe> recipes() {
        List<Crushing.Recipe> out = new ArrayList<>();
        Object g = grinder();
        for (Object in : (Collection<?>) LegacyAccess.invoke(g, "getAllGrindables")) {
            if (in == null) continue;
            Object res = LegacyAccess.invoke(g, "getGrindingResult", in);
            if (res != null) out.add(new Crushing.Recipe(Stacks1710.modern(in), Stacks1710.modern(res), ItemStack.EMPTY, 0, name()));
        }
        return out;
    }

    @Override
    public boolean accepts(ItemStack input) {
        try {
            return Boolean.TRUE.equals(LegacyAccess.invoke(grinder(), "isGrindable", Stacks1710.legacy(input)));
        } catch (RuntimeException e) {
            return true;
        }
    }

    @Override
    public boolean add(Crushing.Recipe r) {
        try {
            LegacyAccess.invoke(grinder(), "addAPIRecipe", Stacks1710.legacy(r.input()), Stacks1710.legacy(r.output()));
            return accepts(r.input());
        } catch (RuntimeException e) {
            return false;
        }
    }
}
