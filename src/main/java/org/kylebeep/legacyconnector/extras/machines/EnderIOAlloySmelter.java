/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/enderio/EnderIOHubMachines (AlloySmelter), through
 * LegacyAccess.
 */
package org.kylebeep.legacyconnector.extras.machines;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.extras.legacy.SideBySide;

/** Ender IO's Alloy Smelter, 1.7.10 or 1.12.2, as an {@link Alloying} machine, through its own recipe manager. */
final class EnderIOAlloySmelter implements Alloying.Machine {
    private static final int SLOTS = 3;
    /** What most of Ender IO 1.7.10's own Alloy Smelter recipes cost ({@code AlloySmelterRecipes_Core.xml}). */
    private static final int ENERGY = 5000;
    private static final float EXPERIENCE = 0.3F;

    private final EnderIOClasses eio;

    EnderIOAlloySmelter(boolean newer) {
        eio = new EnderIOClasses(newer);
    }

    private Object manager() {
        return eio.manager("alloy.AlloyRecipeManager", "alloysmelter.AlloyRecipeManager");
    }

    @Override
    public String name() {
        return "Ender IO " + eio.mc.version.id() + " Alloy Smelter";
    }

    @Override
    public boolean available() {
        return manager() != null;
    }

    @Override
    public List<Alloying.Alloy> recipes() {
        List<Alloying.Alloy> out = new ArrayList<>();
        for (Object r : (Iterable<?>) LegacyAccess.invoke(manager(), "getRecipes")) {
            List<ItemStack> ins = new ArrayList<>();
            for (Object in : (Object[]) LegacyAccess.invoke(r, "getInputs")) ins.add(EnderIOClasses.modern(LegacyAccess.invoke(in, "getInput")));
            out.add(new Alloying.Alloy(ins, EnderIOClasses.modern(LegacyAccess.invoke(r, "getOutput")), name())); // the hub drops one with an empty stack
        }
        return out;
    }

    @Override
    public boolean accepts(Alloying.Alloy alloy) {
        if (alloy.inputs().size() > SLOTS) return true; // cannot make it
        try {
            Class<?> slotInput = eio.newer ? eio.recipeClass("MachineRecipeInput") : SideBySide.older("crazypants.enderio.machine.MachineRecipeInput");
            List<Object> probe = new ArrayList<>();
            for (ItemStack in : alloy.inputs()) {
                Object stack = eio.legacy(in);
                if (stack == null) return true; // no form in this version: never add
                probe.add(LegacyAccess.newInstance(slotInput, probe.size(), stack));
            }
            return (eio.newer ? LegacyAccess.invoke(manager(), "getRecipeForInputs", eio.ignore(), eio.list(probe))
                    : LegacyAccess.invoke(manager(), "getRecipeForInputs", array(slotInput, probe))) != null;
        } catch (RuntimeException e) {
            return true;
        }
    }

    @Override
    public boolean add(Alloying.Alloy alloy) {
        if (alloy.inputs().size() > SLOTS) return false;
        try {
            Object made = eio.legacy(alloy.output());
            if (made == null) return false;
            List<Object> ins = new ArrayList<>();
            for (ItemStack in : alloy.inputs()) {
                Object stack = eio.legacy(in);
                if (stack == null) return false;
                ins.add(LegacyAccess.newInstance(eio.recipeClass("RecipeInput"), stack, true));
            }
            if (eio.newer) {
                LegacyAccess.invoke(manager(), "addRecipe", true, eio.list(ins), made, ENERGY, EXPERIENCE, eio.ignore());
                return true;
            }
            Object recipe = LegacyAccess.newInstance(eio.recipeClass("Recipe"), LegacyAccess.newInstance(eio.recipeClass("RecipeOutput"), made), ENERGY,
                    EnderIOClasses.constant(eio.recipeClass("RecipeBonusType"), "NONE"), array(eio.recipeClass("RecipeInput"), ins));
            LegacyAccess.invoke(manager(), "addRecipe", LegacyAccess.newInstance(eio.recipeClass("BasicManyToOneRecipe"), recipe));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static Object array(Class<?> type, List<Object> entries) {
        Object out = Array.newInstance(type, entries.size());
        for (int i = 0; i < entries.size(); i++) Array.set(out, i, entries.get(i));
        return out;
    }
}
