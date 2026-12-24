/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/enderio/EnderIOHubMachines (SagMill), through LegacyAccess.
 */
package org.kylebeep.legacyconnector.extras.machines;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.extras.legacy.Mc;

/** Ender IO's SAG Mill, 1.7.10 or 1.12.2, as a {@link Crushing} machine, through its own recipe manager. */
final class EnderIOSagMill implements Crushing.Machine {
    /** What most of Ender IO 1.7.10's own SAG Mill recipes cost ({@code SAGMillRecipes_Core.xml}). */
    private static final int OLDER_ENERGY = 2400;

    private final EnderIOClasses eio;

    EnderIOSagMill(boolean newer) {
        eio = new EnderIOClasses(newer);
    }

    private Object manager() {
        return eio.manager("crusher.CrusherRecipeManager", "sagmill.SagMillRecipeManager");
    }

    @Override
    public String name() {
        return "Ender IO " + eio.mc.version.id() + " SAG Mill";
    }

    @Override
    public boolean available() {
        return manager() != null;
    }

    @Override
    public List<Crushing.Recipe> recipes() {
        List<Crushing.Recipe> out = new ArrayList<>();
        for (Object r : (Iterable<?>) LegacyAccess.invoke(manager(), "getRecipes")) {
            Object[] ins = (Object[]) LegacyAccess.invoke(r, "getInputs");
            Object[] outs = (Object[]) LegacyAccess.invoke(r, "getOutputs");
            if (ins.length != 1 || outs.length == 0) continue;
            ItemStack second = outs.length > 1 ? EnderIOClasses.modern(LegacyAccess.invoke(outs[1], "getOutput")) : ItemStack.EMPTY;
            int chance = second.isEmpty() ? 0 : Math.round(100 * Mc.callFloat(outs[1], "getChance"));
            out.add(new Crushing.Recipe(EnderIOClasses.modern(LegacyAccess.invoke(ins[0], "getInput")),
                    EnderIOClasses.modern(LegacyAccess.invoke(outs[0], "getOutput")), second, chance, name()));
        }
        return out;
    }

    @Override
    public boolean accepts(ItemStack input) {
        Object stack = eio.legacy(input);
        if (stack == null) return true; // no form in this version: never add
        try {
            return (eio.newer ? LegacyAccess.invoke(manager(), "getRecipeForInput", eio.ignore(), stack)
                    : LegacyAccess.invoke(manager(), "getRecipeForInput", stack)) != null;
        } catch (RuntimeException e) {
            return true;
        }
    }

    @Override
    public boolean add(Crushing.Recipe r) {
        try {
            Object in = eio.legacy(r.input());
            Object main = eio.legacy(r.output());
            if (in == null || main == null) return false;
            Object second = r.secondary() == null ? null : eio.legacy(r.secondary());
            Object outs = Array.newInstance(eio.recipeClass("RecipeOutput"), second == null ? 1 : 2);
            Array.set(outs, 0, LegacyAccess.newInstance(eio.recipeClass("RecipeOutput"), main, 1F));
            if (second != null) Array.set(outs, 1, LegacyAccess.newInstance(eio.recipeClass("RecipeOutput"), second, Math.clamp(r.chance(), 1, 100) / 100F));
            Object input = LegacyAccess.newInstance(eio.recipeClass("RecipeInput"), in, true);
            Object bonus = EnderIOClasses.constant(eio.recipeClass("RecipeBonusType"), "MULTIPLY_OUTPUT");
            Object recipe = eio.newer
                    ? LegacyAccess.newInstance(eio.recipeClass("Recipe"), input, ((Number) LegacyAccess.getStatic(manager().getClass(), "INGOT_ENERGY_COST")).intValue(),
                            bonus, eio.ignore(), outs)
                    : LegacyAccess.newInstance(eio.recipeClass("Recipe"), input, OLDER_ENERGY, bonus, outs);
            LegacyAccess.invoke(manager(), "addRecipe", recipe);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
