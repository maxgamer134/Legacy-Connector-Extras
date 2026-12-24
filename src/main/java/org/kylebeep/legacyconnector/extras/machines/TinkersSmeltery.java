/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/tinkers/SmelteryAlloys1710, through LegacyAccess.
 */
package org.kylebeep.legacyconnector.extras.machines;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.extras.legacy.Mc;
import org.kylebeep.legacyconnector.extras.legacy.SideBySide;

/**
 * Tinkers' Construct 1.7.10's smeltery as an {@link Alloying} machine. Its alloys are fluid mixes ({@code Smeltery.getAlloyList()}); one becomes an
 * item alloy when every fluid casts into an ingot on the casting table (144 mB), with the ratio reduced to whole ingots. An item alloy is added as an
 * alloy mix when every ingot melts into a fluid ({@code Smeltery.getSmelteryResult}).
 */
final class TinkersSmeltery implements Alloying.Machine {
    private static final int INGOT = 144;
    /** Ingots a shared alloy may take in: what a machine or a crafting grid can hold. */
    private static final int MOST_INGOTS = 9;
    private static final String ORES = "net.minecraftforge.oredict.OreDictionary";
    private static final String FLUID_STACK = "net.minecraftforge.fluids.FluidStack";

    private static Class<?> smeltery() {
        return SideBySide.older("tconstruct.library.crafting.Smeltery");
    }

    @Override
    public String name() {
        return "Tinkers' Construct 1.7.10 Smeltery";
    }

    @Override
    public boolean available() {
        return smeltery() != null;
    }

    private static List<?> mixes() {
        return List.copyOf((List<?>) LegacyAccess.invokeStatic(smeltery(), "getAlloyList"));
    }

    /** Fluid name -> the ingot its 144 mB cast into on the casting table. */
    private static Map<String, ItemStack> ingots() {
        Map<String, ItemStack> out = new HashMap<>();
        Object table = LegacyAccess.invokeStatic(SideBySide.older("tconstruct.library.TConstructRegistry"), "getTableCasting");
        for (Object r : (List<?>) LegacyAccess.invoke(table, "getCastingRecipes")) {
            Object metal = Mc.get(r, "castingMetal");
            Object output = Mc.get(r, "output");
            if (metal == null || output == null || SideBySide.amount(metal) != INGOT || !isIngot(output)) continue;
            String fluid = SideBySide.fluidName(metal);
            if (!fluid.isEmpty()) out.putIfAbsent(fluid, Stacks1710.modern(output));
        }
        return out;
    }

    private static boolean isIngot(Object legacyStack) {
        for (int id : (int[]) Mc.V1_7_10.callStatic(ORES, "getOreIDs", legacyStack)) {
            if (String.valueOf(Mc.V1_7_10.callStatic(ORES, "getOreName", id)).startsWith("ingot")) return true;
        }
        return false;
    }

    @Override
    public List<Alloying.Alloy> recipes() {
        List<Alloying.Alloy> out = new ArrayList<>();
        Map<String, ItemStack> ingots = ingots();
        for (Object mix : mixes()) {
            Object result = Mc.get(mix, "result");
            List<?> mixers = (List<?>) Mc.get(mix, "mixers");
            ItemStack made = ingots.get(SideBySide.fluidName(result));
            if (made == null) continue;
            int part = SideBySide.amount(result);
            for (Object m : mixers) part = gcd(part, SideBySide.amount(m));
            if (part <= 0) continue;
            List<ItemStack> inputs = new ArrayList<>();
            int total = 0;
            for (Object m : mixers) {
                ItemStack ingot = ingots.get(SideBySide.fluidName(m));
                int count = SideBySide.amount(m) / part;
                total += count;
                if (ingot != null) inputs.add(ingot.copyWithCount(count));
            }
            int count = SideBySide.amount(result) / part;
            if (inputs.size() == mixers.size() && total <= MOST_INGOTS && count <= made.getMaxStackSize()) {
                out.add(new Alloying.Alloy(inputs, made.copyWithCount(count), name()));
            }
        }
        return out;
    }

    static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    /** What one of the item melts into (1.7.10 fluid stack), or null. */
    private static Object melt(ItemStack s) {
        Object fluid = LegacyAccess.invokeStatic(smeltery(), "getSmelteryResult", Stacks1710.legacy(s.copyWithCount(1)));
        return SideBySide.fluidName(fluid).isEmpty() ? null : fluid;
    }

    @Override
    public boolean accepts(Alloying.Alloy alloy) {
        try {
            Object made = melt(alloy.output());
            if (made == null) return true; // the output does not melt: cannot make it
            String fluid = SideBySide.fluidName(made);
            for (Object mix : mixes()) if (fluid.equals(SideBySide.fluidName(Mc.get(mix, "result")))) return true;
            return false;
        } catch (RuntimeException e) {
            return true;
        }
    }

    @Override
    public boolean add(Alloying.Alloy alloy) {
        try {
            Object made = melt(alloy.output());
            if (made == null) return false;
            Object mixers = Array.newInstance(Mc.V1_7_10.cls(FLUID_STACK), alloy.inputs().size());
            int i = 0;
            for (ItemStack in : alloy.inputs()) {
                Object fluid = melt(in);
                if (fluid == null) return false;
                Array.set(mixers, i++, times(fluid, in.getCount())); // by the item's own melting value: a dust may melt to less than an ingot
            }
            LegacyAccess.invokeStatic(smeltery(), "addAlloyMixing", times(made, alloy.output().getCount()), mixers);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static Object times(Object fluidStack, int count) {
        return Mc.V1_7_10.make(FLUID_STACK, Mc.call(fluidStack, "getFluid"), SideBySide.amount(fluidStack) * count);
    }
}
