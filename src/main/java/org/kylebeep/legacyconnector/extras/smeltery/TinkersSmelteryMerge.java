/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/tinkers/TinkersSmelteryMerge, through the addon API.
 */
package org.kylebeep.legacyconnector.extras.smeltery;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.api.LegacyApi;
import org.kylebeep.legacyconnector.api.LegacyMod;
import org.kylebeep.legacyconnector.api.LegacyVersion;
import org.kylebeep.legacyconnector.extras.legacy.FluidNames;
import org.kylebeep.legacyconnector.extras.legacy.Mc;
import org.kylebeep.legacyconnector.extras.legacy.SideBySide;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The smeltery works the same way in both versions (melting by temperature, alloying fluid mixes, casting on tables and basins, fuels), so everything
 * Tinkers' Construct 1.7.10 and its add-ons registered is registered with 1.12.2 too, unless 1.12.2 has its own recipe for the same thing. An item
 * keeps its 1.7.10 melting temperature, a casting recipe its cooling time and whether the cast is used up, a fuel its burning time. 1.7.10's molten
 * fluids become the 1.12.2 fluid of the same metal ({@code iron.molten} is {@code iron}).
 *
 * <p>Deliberate difference: how hot a fuel burns is the fluid's own temperature in 1.12.2; the 1.7.10 fuel's power has no place in its registry.
 */
final class TinkersSmelteryMerge {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/Smeltery");
    /** 1.7.10 temperatures are in degrees above 1.12.2's room temperature of 300 ({@code MeltingRecipe.getUsableTemperature}). */
    private static final int ROOM = 300;
    /** 1.7.10's smeltery never melts an item that needs no more than this ({@code SmelteryLogic.heatItems}); it is also its answer for "none set". */
    private static final int NEVER_MELTS = 20;
    /** What the 1.7.10 smeltery drains for one burning time of a fuel ({@code SmelteryLogic.updateFuelGague}), in mB. */
    private static final int FUEL_PORTION = 15;

    private final Class<?> olderSmeltery;
    private final Class<?> olderRegistry;
    private final Class<?> registry;
    private final Class<?> meltingRecipe;
    private final Class<?> castingRecipe;
    private final Class<?> recipeMatch;
    private final Class<?> pattern;
    private int added, kept, left;

    private TinkersSmelteryMerge() {
        olderSmeltery = need(SideBySide.older("tconstruct.library.crafting.Smeltery"));
        olderRegistry = need(SideBySide.older("tconstruct.library.TConstructRegistry"));
        pattern = need(SideBySide.older("tconstruct.library.util.IPattern"));
        registry = need(SideBySide.newer("slimeknights.tconstruct.library.TinkerRegistry"));
        meltingRecipe = need(SideBySide.newer("slimeknights.tconstruct.library.smeltery.MeltingRecipe"));
        castingRecipe = need(SideBySide.newer("slimeknights.tconstruct.library.smeltery.CastingRecipe"));
        try {
            recipeMatch = meltingRecipe.getField("input").getType(); // Mantle's class, wherever Legacy Connector put it
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Class<?> need(Class<?> c) {
        if (c == null) throw new IllegalStateException("a Tinkers' Construct class is missing");
        return c;
    }

    static void apply() {
        // 1.12.2's classes are also there when its jar is only a library for add-ons (Legacy Connector then runs them on the 1.7.10 mod)
        if (!runs(LegacyVersion.V1_7_10) || !runs(LegacyVersion.V1_12_2)) return;
        TinkersSmelteryMerge m;
        try {
            m = new TinkersSmelteryMerge();
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("The Tinkers' Construct 1.7.10 smeltery is not merged into 1.12.2: these are not the versions the merge knows", e);
            return;
        }
        m.part("melting", m::melting);
        m.part("table casting", () -> m.casting("getTableCasting", "registerTableCasting"));
        m.part("basin casting", () -> m.casting("getBasinCasting", "registerBasinCasting"));
        m.part("alloy", m::alloys);
        m.part("fuel", m::fuels);
    }

    private static boolean runs(LegacyVersion version) {
        for (LegacyMod mod : LegacyApi.mods(version)) if (mod.legacyId().equalsIgnoreCase("tconstruct") && !mod.failed()) return true;
        return false;
    }

    /** One kind of recipe; a failure ends that kind only, and is logged. */
    private void part(String name, Runnable merge) {
        added = kept = left = 0;
        try {
            merge.run();
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Merging the Tinkers' Construct 1.7.10 {} recipes into 1.12.2 stopped", name, e);
        }
        LOG.info("Tinkers' Construct 1.7.10 {} recipes merged into 1.12.2: {} added, {} kept as 1.12.2 has its own, {} left out (no 1.12.2 item or fluid)",
                name, added, kept, left);
    }

    /** Counts a recipe that has no 1.12.2 form, and notes which one for the debug log. */
    private void leave(Object what) {
        left++;
        String name;
        try {
            name = String.valueOf(what);
        } catch (RuntimeException | LinkageError e) {
            name = "?";
        }
        LOG.debug("left out: {}", name);
    }

    private void melting() {
        for (Map.Entry<?, ?> e : Map.copyOf((Map<?, ?>) LegacyAccess.invokeStatic(olderSmeltery, "getSmeltingList")).entrySet()) {
            Object item = Mc.get(e.getKey(), "item");
            int damage = Mc.getInt(e.getKey(), "meta");
            // the 1.7.10 list is looked up by the exact damage value: an entry for "any" never matched an item
            Object older = item == null || damage == SideBySide.ANY ? null : Mc.V1_7_10.make("net.minecraft.item.ItemStack", item, 1, damage);
            Object input = SideBySide.newerStack(older);
            Object fluid = newerFluid(e.getValue());
            int temperature = older == null ? 0 : ((Number) LegacyAccess.invokeStatic(olderSmeltery, "getLiquifyTemperature", older)).intValue();
            if (input == null || fluid == null || temperature <= NEVER_MELTS) {
                leave("melting " + older + " (damage " + damage + ") into " + SideBySide.fluidName(e.getValue()) + " at " + temperature + (input == null ? ", no item" : "") + (fluid == null ? ", no fluid" : ""));
                continue;
            }
            if (LegacyAccess.invokeStatic(registry, "getMelting", input) != null) {
                kept++;
                continue;
            }
            int amount = SideBySide.amount(e.getValue());
            Object match = LegacyAccess.invokeStatic(recipeMatch, "of", input, 1, amount);
            LegacyAccess.invokeStatic(registry, "registerMelting",
                    LegacyAccess.newInstance(meltingRecipe, match, SideBySide.newerFluidStack(fluid, amount), temperature + ROOM));
            added++;
        }
    }

    private void casting(String getter, String register) {
        Object casting = LegacyAccess.invokeStatic(olderRegistry, getter);
        for (Object r : List.copyOf((List<?>) LegacyAccess.invoke(casting, "getCastingRecipes"))) {
            Object metal = Mc.get(r, "castingMetal");
            Object olderCast = Mc.get(r, "cast");
            Object olderOutput = Mc.get(r, "output");
            Object fluid = newerFluid(metal);
            Object output = SideBySide.newerStack(olderOutput);
            List<Object> casts = casts(olderCast);
            if (fluid == null || output == null || (olderCast != null && casts.isEmpty())) {
                leave(register + " " + olderOutput + " from " + SideBySide.fluidName(metal) + " with " + olderCast + (output == null ? ", no item" : "") + (fluid == null ? ", no fluid" : "")
                        + (olderCast != null && casts.isEmpty() ? ", no cast" : ""));
                continue;
            }
            Object probe = casts.isEmpty() ? Mc.V1_12_2.stat("net.minecraft.item.ItemStack", "EMPTY") : casts.get(0);
            if (LegacyAccess.invokeStatic(registry, getter, probe, fluid) != null) {
                kept++;
                continue;
            }
            // a cast made on the table lies where the cast goes, what it was made from where the result goes (CastingBlockLogic.castLiquid)
            boolean madeCast = pattern.isInstance(Mc.item(olderOutput));
            Object recipe = castingRecipe(output, match(olderCast, casts), SideBySide.newerFluidStack(fluid, SideBySide.amount(metal)),
                    Mc.getInt(r, "coolTime"), Mc.getBool(r, "consumeCast"), madeCast);
            LegacyAccess.invokeStatic(registry, register, recipe);
            added++;
        }
    }

    private static List<Object> casts(Object olderCast) {
        if (olderCast == null) return List.of();
        if (SideBySide.anyDamage(olderCast)) return SideBySide.newerOfAnyDamage(olderCast);
        Object cast = SideBySide.newerStack(olderCast);
        return cast == null ? List.of() : List.of(cast);
    }

    /** What the table or basin must hold: nothing, the exact item, or the item in any damage value. */
    private Object match(Object olderCast, List<Object> casts) {
        if (casts.isEmpty()) return null;
        if (!SideBySide.anyDamage(olderCast)) return LegacyAccess.invokeStatic(recipeMatch, "ofNBT", casts.get(0));
        return casts.size() == 1 ? LegacyAccess.invokeStatic(recipeMatch, "of", casts.get(0)) : LegacyAccess.invokeStatic(recipeMatch, "of", new ArrayList<>(casts));
    }

    /** {@code CastingRecipe(output, cast, fluid, time, consumesCast, switchOutputs)}, found by its types: the cast may be null. */
    private Object castingRecipe(Object output, Object cast, Object fluid, int time, boolean consumesCast, boolean switchOutputs) {
        try {
            return castingRecipe.getConstructor(Mc.V1_12_2.cls("net.minecraft.item.ItemStack"), recipeMatch, Mc.V1_12_2.cls("net.minecraftforge.fluids.FluidStack"),
                    int.class, boolean.class, boolean.class).newInstance(output, cast, fluid, time, consumesCast, switchOutputs);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void alloys() {
        Set<String> own = new HashSet<>();
        for (Object a : (List<?>) LegacyAccess.invokeStatic(registry, "getAlloys")) own.add(SideBySide.fluidName(LegacyAccess.invoke(a, "getResult")));
        for (Object mix : List.copyOf((List<?>) LegacyAccess.invokeStatic(olderSmeltery, "getAlloyList"))) {
            Object result = Mc.get(mix, "result");
            Object made = newerFluid(result);
            List<Object> inputs = new ArrayList<>();
            for (Object m : (List<?>) Mc.get(mix, "mixers")) {
                Object fluid = newerFluid(m);
                inputs.add(fluid == null ? null : SideBySide.newerFluidStack(fluid, SideBySide.amount(m)));
            }
            if (made == null || inputs.contains(null) || inputs.size() < 2) {
                leave("alloy " + SideBySide.fluidName(result) + (made == null ? ", no fluid" : ", an input has no fluid"));
                continue;
            }
            Object stack = SideBySide.newerFluidStack(made, SideBySide.amount(result));
            if (own.contains(SideBySide.fluidName(stack))) {
                kept++;
                continue;
            }
            Object array = Array.newInstance(Mc.V1_12_2.cls("net.minecraftforge.fluids.FluidStack"), inputs.size());
            for (int i = 0; i < inputs.size(); i++) Array.set(array, i, inputs.get(i));
            LegacyAccess.invokeStatic(registry, "registerAlloy", stack, array);
            added++;
        }
    }

    private void fuels() {
        Map<?, ?> fuels = (Map<?, ?>) Mc.get(LegacyAccess.getStatic(olderSmeltery, "instance"), "smelteryFuels"); // fluid -> {power, burning time}
        for (Map.Entry<?, ?> e : fuels.entrySet()) {
            Object fluid = e.getKey() == null ? null : newerFluid(String.valueOf(Mc.call(e.getKey(), "getName")));
            if (fluid == null || !(e.getValue() instanceof Integer[] data) || data.length < 2) {
                leave("fuel " + e.getKey());
                continue;
            }
            Object stack = SideBySide.newerFluidStack(fluid, FUEL_PORTION);
            if (Boolean.TRUE.equals(LegacyAccess.invokeStatic(registry, "isSmelteryFuel", stack))) {
                kept++;
                continue;
            }
            LegacyAccess.invokeStatic(registry, "registerSmelteryFuel", stack, data[1]);
            added++;
        }
    }

    private static Object newerFluid(Object olderStack) {
        return olderStack == null ? null : newerFluid(SideBySide.fluidName(olderStack));
    }

    private static Object newerFluid(String olderName) {
        return olderName.isEmpty() ? null : SideBySide.newerFluid(FluidNames.smeltery(olderName));
    }
}
