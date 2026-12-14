/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/RotaryCraftHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import java.util.List;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/** MOD-SPECIFIC: runtime side of the RotaryCraft fixes ({@code loader/.../compat/ports/RotaryCraftFixes}). */
public final class RotaryCraftHooks {
    private static final Mc MC = Mc.V1_7_10;
    private static final String STACK = "net.minecraft.item.ItemStack";

    private RotaryCraftHooks() {}

    /** ItemEnginePlacer tooltip: the damage line only for a damaged engine. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean damageLine(List list, Object line, int damage) {
        return damage > 0 && list.add(line);
    }

    /** ItemMulti: a belt or chain used on no hub forgets the stored hub ("end1"), nothing else. */
    public static void clearHub(Object stack) {
        Object tag = Mc.call(stack, "getTagCompound"); // stackTagCompound
        if (tag == null) return;
        Mc.call(tag, "removeTag", "end1");
        if (Mc.callBool(tag, "hasNoTags")) Mc.call(stack, "setTagCompound", (Object) null);
    }

    /**
     * Worktable uncrafting (BUGS.md #3456): the gearbox's stored bearing type, or the gearbox's own type when the "bearing" tag is missing or
     * names no type (1.7.10 called {@code GearboxTypes.valueOf("")} and crashed on gearboxes made before bearings were stored).
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Enum<?> bearing(String name, Enum<?> fallback) {
        if (fallback == null || name == null || name.isEmpty()) return fallback;
        try {
            return Enum.valueOf((Class) fallback.getDeclaringClass(), name);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static final java.util.Set<String> LIQUID_OXYGEN = java.util.Set.of("oxygen", "rc liquid oxygen", "liquidoxygen", "liquid oxygen", "lox");

    /**
     * Pulse jet furnace (BUGS.md #3449): the accelerant tank takes liquid oxygen from other mods too, as the handbook says ("Can accept liquid
     * oxygen accelerant"); 1.7.10 compared with the one fluid registered as "oxygen".
     */
    public static boolean oxygen(Object fluid, Object registeredOxygen) {
        if (fluid == null) return false;
        if (fluid.equals(registeredOxygen)) return true;
        if (!MC.is(fluid, "net.minecraftforge.fluids.Fluid")) return false;
        Object name = Mc.call(fluid, "getName");
        return name instanceof String n && LIQUID_OXYGEN.contains(n.toLowerCase(java.util.Locale.ROOT));
    }

    /** Crafting pattern screen (BUGS.md #3408): a double-click collects only from the player's inventory, never from the ghost recipe grid. */
    public static boolean patternMerge(Object slot) {
        return slot != null && MC.is(Mc.get(slot, "inventory"), "net.minecraft.entity.player.InventoryPlayer");
    }

    /** Gearbox cooling (BUGS.md #3280): a running gearbox that generates heat does not cool at the same time (it heated and cooled every tick). */
    public static int coolStep(int cool, int omega, boolean heats) {
        return omega > 0 && heats ? 0 : cool;
    }

    /**
     * Blast furnace recipe slots (BUGS.md #3291): an item of a shapeless recipe (ReactorCraft's cadmium-indium-silver alloy) fits any of the
     * nine slots; 1.7.10 asked for its position in the recipe, which a shapeless recipe does not have, so no slot accepted it.
     */
    public static boolean blastSlot(java.util.Collection<?> slots, Object index, Object crafting, Object is) {
        if (slots != null && slots.contains(index)) return true;
        if (is == null || crafting == null) return false;
        Object recipe = Reflect.get(crafting, "recipe");
        List<?> inputs;
        if (MC.is(recipe, "net.minecraft.item.crafting.ShapelessRecipes")) inputs = (List<?>) Mc.get(recipe, "recipeItems");
        else if (MC.is(recipe, "net.minecraftforge.oredict.ShapelessOreRecipe")) inputs = (List<?>) Mc.call(recipe, "getInput");
        else return false;
        for (Object input : inputs) {
            if (oreMatch(input, is)) return true;
            if (input instanceof java.util.Collection<?> options) {
                for (Object o : options) if (oreMatch(o, is)) return true;
            }
        }
        return false;
    }

    /** {@code OreDictionary.itemMatches(target, is, false)} for a legacy stack {@code target}. */
    private static boolean oreMatch(Object target, Object is) {
        return MC.is(target, STACK) && Boolean.TRUE.equals(MC.callStatic("net.minecraftforge.oredict.OreDictionary", "itemMatches", target, is, false));
    }

    private static final Class<?>[] NONE = {};

    /**
     * AutoCrafter.tryCrafting (BUGS.md #3406, #3407), the 1.7.10 method with two fixes. Missing ingredients are still crafted from other
     * pattern slots, but the intermediates are only reserved in their output slots; every ingredient is then counted again, and only when the
     * whole recipe is present is anything taken. 1.7.10 deleted the intermediates as soon as they were made, without counting the other
     * ingredients again (an intermediate could use them up, and the item was made without them), and a cycle that failed afterwards voided the
     * intermediates it had made.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean tryCraft(Object self, int i, Object out, Object[] items, int d) {
        if (self == null || out == null || items == null) return false;
        Class<?> stackClass = MC.cls(STACK);
        Object[] inv = (Object[]) Reflect.get(self, "inv");
        int slot = i + 18;
        int size = inv[slot] != null ? Mc.count(inv[slot]) : 0;
        int made = Mc.count(out);
        if (inv[slot] != null && !(match(self, out, inv[slot]) && size + made <= Mc.callInt(out, "getMaxStackSize"))) return false;
        if (inv[i + 36] != null) return false;
        Class<?> mapClass = Reflect.modClass(self, "Reika.DragonAPI.Instantiable.Data.Maps.ItemHashMap");
        if (mapClass == null) return false;
        Object counts;
        try {
            counts = mapClass.getConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        Class<?>[] key = {stackClass};
        for (int k = 0; k < 9 && k < items.length; k++) {
            if (items[k] == null) continue;
            Integer req = (Integer) Reflect.invoke(counts, "get", key, items[k]);
            Reflect.invoke(counts, "put", new Class<?>[] {stackClass, Object.class}, items[k], (req == null ? 0 : req) + 1);
        }
        java.util.List<Object> keys = new java.util.ArrayList<>((java.util.Collection<Object>) Reflect.invoke(counts, "keySet", NONE));
        java.util.Map<Object, java.util.Map<Integer, Integer>> reserved = new java.util.IdentityHashMap<>();
        for (Object is : keys) {
            if (match(self, out, is)) continue;
            int req = (Integer) Reflect.invoke(counts, "get", key, is);
            int missing = req - available(self, is) - total(reserved.get(is));
            if (missing <= 0) continue;
            if (d >= 40) return false;
            if (!Boolean.TRUE.equals(Reflect.invoke(self, "canCraftIntermediates", new Class<?>[] {stackClass, mapClass}, out, counts))) return false;
            java.util.Map<Integer, Integer> mine = reserved.computeIfAbsent(is, k -> new java.util.HashMap<>());
            int run = 0;
            for (int s = 0; s < 18 && run < missing; s++) {
                Object sub = Reflect.invoke(self, "getSlotRecipeOutput", new Class<?>[] {int.class}, s);
                if (sub == null || !match(self, is, sub)) continue;
                int each = Math.max(1, Mc.count(sub));
                while (run < missing && Boolean.TRUE.equals(Reflect.invoke(self, "attemptSlotCrafting", new Class<?>[] {int.class, int.class}, s, d + 1))) {
                    int add = Math.min(each, missing - run);
                    run += each;
                    mine.merge(s, add, Integer::sum);
                }
            }
            if (run < missing) return false; // what was made stays in the output slots
        }
        // count everything again: an intermediate may have used up another ingredient of this recipe
        for (Object is : keys) {
            int req = (Integer) Reflect.invoke(counts, "get", key, is);
            if (available(self, is) + total(reserved.get(is)) < req) return false;
        }
        for (Object is : keys) {
            java.util.Map<Integer, Integer> mine = reserved.get(is);
            if (mine == null) continue;
            int req = (Integer) Reflect.invoke(counts, "get", key, is);
            int take = Math.max(0, req - available(self, is));
            for (java.util.Map.Entry<Integer, Integer> e : mine.entrySet()) {
                if (take <= 0) break;
                int s = e.getKey() + 18;
                if (inv[s] == null) continue;
                int n = Math.min(take, Math.min(e.getValue(), Mc.count(inv[s])));
                Mc.setCount(inv[s], Mc.count(inv[s]) - n);
                if (Mc.count(inv[s]) <= 0) inv[s] = null;
                take -= n;
            }
        }
        size = inv[slot] != null ? Mc.count(inv[slot]) : 0;
        Reflect.invoke(self, "craft", new Class<?>[] {int.class, int.class, stackClass, mapClass}, slot, size, out, counts);
        return true;
    }

    private static boolean match(Object self, Object a, Object b) {
        Class<?> helper = Reflect.modClass(self, "Reika.DragonAPI.Libraries.Registry.ReikaItemHelper");
        Class<?> stackClass = MC.cls(STACK);
        return helper != null && Boolean.TRUE.equals(Reflect.invoke(helper, "matchStacks", new Class<?>[] {stackClass, stackClass}, a, b));
    }

    private static int available(Object self, Object is) {
        return ((Number) Reflect.invoke(self, "getAvailableIngredients", new Class<?>[] {MC.cls(STACK)}, is)).intValue();
    }

    private static int total(java.util.Map<Integer, Integer> reserved) {
        int n = 0;
        if (reserved != null) for (int v : reserved.values()) n += v;
        return n;
    }

    /** Meat grinder: sheep give mutton (DragonAPI's food table predates it). */
    public static Object foodItem(Object food, Object living) {
        if (food != null || !MC.is(living, "net.minecraft.entity.Entity") || !(Mc.entity(living) instanceof net.minecraft.world.entity.animal.Sheep)) return food;
        return MC.stack(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.MUTTON));
    }

    /**
     * Reservoir combining: the second reservoir stays in the grid, empty (the recipe's crafting remainder). 1.7.10 tagged the result and
     * handed it back from an ItemCraftedEvent, which automated crafting never posts. {@code basicItem} is the recipe's empty reservoir.
     */
    public static Object[] reservoirRemainder(Object recipe, Object grid) {
        // a real ItemStack[]: the patched code casts the result back to it
        Object[] out = (Object[]) java.lang.reflect.Array.newInstance(MC.cls(STACK), Mc.callInt(grid, "getSizeInventory"));
        int filled = 0, last = -1;
        for (int i = 0; i < out.length; i++) {
            if (Mc.call(grid, "getStackInSlot", i) == null) continue;
            filled++;
            last = i;
        }
        Object empty = Reflect.get(recipe, "basicItem");
        if (filled == 2 && MC.is(empty, STACK)) out[last] = Mc.call(empty, "copy");
        return out;
    }
}
