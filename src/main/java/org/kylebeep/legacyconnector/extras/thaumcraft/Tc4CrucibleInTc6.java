/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/thaumcraft/Tc4CrucibleInTc6.
 */
package org.kylebeep.legacyconnector.extras.thaumcraft;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.kylebeep.legacyconnector.api.LegacyEntities;
import org.kylebeep.legacyconnector.api.LegacyItems;
import org.kylebeep.legacyconnector.api.LegacyVersion;
import org.kylebeep.legacyconnector.extras.legacy.Mc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MOD-SPECIFIC (Thaumcraft 6's crucible making Thaumcraft 4's crucible recipes; loader side: {@code transform/compat/CrucibleInfusionMerge}).
 * The crucible works the same way in both versions, so TC6's crucible is the crucible and TC4's recipes are merged into it: when TC6 has
 * no recipe for the catalyst and the crucible's aspects, TC4 looks for one itself ({@code findMatchingCrucibleRecipe}, with TC4's research
 * check for the player). Aspects match by name; an aspect TC6 no longer has cannot be in a TC6 crucible, so a TC4 recipe asking for one
 * stays TC4's. The result is TC4's, as the newer version's item where both versions have it (core/VersionTwins); TC6 then takes the
 * recipe's aspects out of the crucible as for its own recipes.
 *
 * <p>Infusion changed between the versions, so TC6's matrix runs TC4's infusion recipes TC6's way: when TC6 has no recipe for the central
 * item and the pedestals, TC4 looks for one (with its research check); it reaches TC6 as a TC6 infusion with TC4's result, essentia and
 * instability, and TC6's matrix does the rest (essentia from jars, its stabilizers, its instability events). TC4 recipes that change the
 * central item's NBT (the result is a tag, not an item) and TC4's infusion enchanting stay TC4's.
 */
public final class Tc4CrucibleInTc6 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/ThaumcraftCrucible");
    private static final String[] PREFIXES = org.kylebeep.legacyconnector.extras.legacy.SideBySide.olderPrefixes();
    private static final Map<Class<?>, Method> OWN = new ConcurrentHashMap<>();
    private static volatile Object[] tc4; // {find method, Aspect class, AspectList class, recipe aspects field}
    private static volatile boolean tc4Missing;
    private static boolean warned;

    private static final String STACK = "net.minecraft.item.ItemStack";

    private Tc4CrucibleInTc6() {}

    /** True for a non-empty 1.12.2 stack. */
    private static boolean stack12(Object o) {
        return Mc.V1_12_2.is(o, STACK) && !Mc.callBool(o, "isEmpty");
    }

    /** A copy of a 1.12.2 stack with a count of 1. */
    private static Object one12(Object stack) {
        Object copy = Mc.call(stack, "copy");
        Mc.call(copy, "setCount", 1);
        return copy;
    }

    /** A 1.7.10 stack TC4 produced as the newer version's item in a 1.12.2 stack, or null when it has no item (an NBT result). */
    private static Object result12(Object out4) {
        if (!Mc.V1_7_10.is(out4, STACK) || Mc.item(out4) == null) return null;
        var result = org.kylebeep.legacyconnector.extras.twins.TwinResults.result(LegacyItems.fromLegacy(out4).copy());
        return LegacyItems.toLegacy(result, LegacyVersion.V1_12_2);
    }

    /** TC6's crucible: the recipe for this item thrown into these aspects. */
    public static Object find(Object player, Object aspects, Object item, Class<?> manager) {
        Method own = OWN.computeIfAbsent(manager, Tc4CrucibleInTc6::own);
        try {
            Object recipe = own.invoke(null, player, aspects, item);
            if (recipe != null || player == null || aspects == null) return recipe;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Thaumcraft 6 crucible lookup failed", e.getCause() != null ? e.getCause() : e);
        }
        try {
            return older(player, aspects, item, own.getReturnType(), manager);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                LOG.warn("Thaumcraft 4 recipes in the Thaumcraft 6 crucible: lookup failed ({}); only TC6 recipes are made", e.toString());
            }
            return null;
        }
    }

    private static final Map<Class<?>, Method> OWN_INFUSION = new ConcurrentHashMap<>();
    private static volatile Method tc4Infusion;

    /** TC6's infusion matrix: the recipe for the central item and these pedestal items. */
    public static Object infusion(Object components, Object central, Object player, Class<?> manager) {
        Method own = OWN_INFUSION.computeIfAbsent(manager, m -> named(m, "findMatchingInfusionRecipe"));
        try {
            Object recipe = own.invoke(null, components, central, player);
            if (recipe != null || player == null) return recipe;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Thaumcraft 6 infusion lookup failed", e.getCause() != null ? e.getCause() : e);
        }
        try {
            return olderInfusion((java.util.List<?>) components, central, player, own.getReturnType(), manager);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                LOG.warn("Thaumcraft 4 recipes in the Thaumcraft 6 infusion matrix: lookup failed ({}); only TC6 recipes are made", e.toString());
            }
            return null;
        }
    }

    private static Method named(Class<?> manager, String name) {
        for (Method m : manager.getMethods()) if (m.getName().equals(name) && m.getParameterCount() == 3) return m;
        throw new IllegalStateException("no " + name + " in " + manager.getName());
    }

    private static Object olderInfusion(java.util.List<?> components, Object central, Object player, Class<?> recipeType, Class<?> manager6)
            throws ReflectiveOperationException {
        Object[] t = tc4();
        if (t == null || !stack12(central)) return null;
        Object middle = central;
        Class<?> stack4 = Mc.V1_7_10.cls(STACK);
        Method find = tc4Infusion;
        if (find == null) {
            Class<?> manager4 = ((Method) t[0]).getDeclaringClass();
            find = manager4.getMethod("findMatchingInfusionRecipe", java.util.ArrayList.class, stack4,
                    Mc.V1_7_10.cls("net.minecraft.entity.player.EntityPlayer"));
            tc4Infusion = find;
        }
        // player: a 1.12.2 EntityPlayer
        if (!(LegacyEntities.fromLegacy(player) instanceof net.minecraft.world.entity.player.Player modernPlayer)) return null;
        Object player4 = LegacyEntities.toLegacy(modernPlayer, LegacyVersion.V1_7_10);
        java.util.ArrayList<Object> comps4 = new java.util.ArrayList<>();
        java.util.List<Object> comps6 = new java.util.ArrayList<>();
        for (Object c : components) {
            if (!stack12(c)) continue;
            comps4.add(LegacyItems.toLegacy(LegacyItems.fromLegacy(c).copy(), LegacyVersion.V1_7_10));
            comps6.add(Mc.call(c, "copy"));
        }
        Object central4 = LegacyItems.toLegacy(LegacyItems.fromLegacy(middle).copy(), LegacyVersion.V1_7_10);
        Object recipe4 = find.invoke(null, comps4, central4, player4);
        if (recipe4 == null) return null;
        Object out4 = recipe4.getClass().getMethod("getRecipeOutput", stack4).invoke(recipe4, central4);
        Object result12 = result12(out4);
        if (result12 == null) return null; // NBT results stay TC4's
        Object list6 = aspects6((Object) recipe4.getClass().getMethod("getAspects", stack4).invoke(recipe4, central4), manager6);
        if (list6 == null) return null;
        int instability = (Integer) recipe4.getClass().getMethod("getInstability", stack4).invoke(recipe4, central4);
        Object centralCopy = one12(middle);
        for (Object c : comps6) Mc.call(c, "setCount", 1);
        return recipeType.getConstructor(String.class, Object.class, int.class, list6.getClass(), Object.class, Object[].class)
                .newInstance(Tc4ArcaneInTc6.MARKER, result12, instability, list6, centralCopy, comps6.toArray());
    }

    /** A TC4 aspect list as TC6's, by name; null when TC6 lacks one of its aspects. */
    private static Object aspects6(Object list4, Class<?> manager6) throws ReflectiveOperationException {
        String prefix6 = manager6.getName().substring(0, manager6.getName().length() - "thaumcraft.common.lib.crafting.ThaumcraftCraftingManager".length());
        ClassLoader loader = manager6.getClassLoader();
        Class<?> aspect6 = Class.forName(prefix6 + "thaumcraft.api.aspects.Aspect", true, loader);
        Class<?> list6Type = Class.forName(prefix6 + "thaumcraft.api.aspects.AspectList", true, loader);
        Object list6 = list6Type.getConstructor().newInstance();
        if (list4 == null) return list6;
        Method add6 = list6Type.getMethod("add", aspect6, int.class);
        Method getAspect6 = aspect6.getMethod("getAspect", String.class);
        for (Object a : (Object[]) list4.getClass().getMethod("getAspects").invoke(list4)) {
            if (a == null) continue;
            Object a6 = getAspect6.invoke(null, (String) a.getClass().getMethod("getTag").invoke(a));
            if (a6 == null) return null;
            add6.invoke(list6, a6, (Integer) list4.getClass().getMethod("getAmount", a.getClass()).invoke(list4, a));
        }
        return list6;
    }

    private static Method own(Class<?> manager) {
        for (Method m : manager.getMethods()) {
            if (m.getName().equals("findMatchingCrucibleRecipe") && m.getParameterCount() == 3) return m;
        }
        throw new IllegalStateException("no findMatchingCrucibleRecipe in " + manager.getName());
    }

    private static Object[] tc4() {
        if (tc4 != null || tc4Missing) return tc4;
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        for (String p : PREFIXES) {
            try {
                Class<?> manager = Class.forName(p + "thaumcraft.common.lib.crafting.ThaumcraftCraftingManager", true, loader);
                Method find = manager.getMethod("findMatchingCrucibleRecipe", String.class,
                        Class.forName(p + "thaumcraft.api.aspects.AspectList", true, loader), Mc.V1_7_10.cls(STACK));
                Class<?> aspect = Class.forName(p + "thaumcraft.api.aspects.Aspect", true, loader);
                Class<?> list = Class.forName(p + "thaumcraft.api.aspects.AspectList", true, loader);
                Field recipeAspects = Class.forName(p + "thaumcraft.api.crafting.CrucibleRecipe", true, loader).getField("aspects");
                tc4 = new Object[] {find, aspect, list, recipeAspects};
                return tc4;
            } catch (ReflectiveOperationException | LinkageError e) {
                // not this prefix (TC6's own manager takes a player, not a name)
            }
        }
        tc4Missing = true;
        return null;
    }

    private static Object older(Object player, Object aspects6, Object item, Class<?> recipeType, Class<?> manager6) throws ReflectiveOperationException {
        Object[] t = tc4();
        if (t == null || !stack12(item)) return null;
        Object stack = item;
        String name = (String) player.getClass().getMethod("getName").invoke(player);
        // TC6's aspects as TC4's, by name
        Object list4 = ((Class<?>) t[2]).getConstructor().newInstance();
        Method add4 = list4.getClass().getMethod("add", (Class<?>) t[1], int.class);
        Method getAspect4 = ((Class<?>) t[1]).getMethod("getAspect", String.class);
        for (Object a : (Object[]) aspects6.getClass().getMethod("getAspects").invoke(aspects6)) {
            if (a == null) continue;
            Object a4 = getAspect4.invoke(null, (String) a.getClass().getMethod("getTag").invoke(a));
            int amount = (Integer) aspects6.getClass().getMethod("getAmount", a.getClass()).invoke(aspects6, a);
            if (a4 != null && amount > 0) add4.invoke(list4, a4, amount);
        }
        var modern = LegacyItems.fromLegacy(stack).copyWithCount(1);
        Object legacyItem = LegacyItems.toLegacy(modern, LegacyVersion.V1_7_10);
        Object recipe4 = ((Method) t[0]).invoke(null, name, list4, legacyItem);
        if (recipe4 == null) return null;
        // the result, as the newer version's item
        Object out4 = recipe4.getClass().getMethod("getRecipeOutput").invoke(recipe4);
        Object result12 = result12(out4);
        if (result12 == null) return null;
        // TC4's recipe aspects as TC6's, by name (null: TC6 cannot hold one of them)
        Object list6 = aspects6(((Field) t[3]).get(recipe4), manager6);
        if (list6 == null) return null;
        Object catalyst = one12(stack);
        return recipeType.getConstructor(String.class, Mc.V1_12_2.cls(STACK), Object.class, list6.getClass())
                .newInstance(Tc4ArcaneInTc6.MARKER, result12, catalyst, list6);
    }
}
