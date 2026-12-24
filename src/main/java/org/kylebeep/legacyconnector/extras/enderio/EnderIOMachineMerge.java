/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/enderio/EnderIOMachineMerge, through the addon API.
 */
package org.kylebeep.legacyconnector.extras.enderio;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.extras.legacy.FluidNames;
import org.kylebeep.legacyconnector.extras.legacy.Mc;
import org.kylebeep.legacyconnector.extras.legacy.SideBySide;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ender IO's machine recipes work the same way in both versions (inputs with slots and multipliers, outputs with chances and experience, an energy
 * cost, a sag mill bonus type; 1.12.2 adds a machine tier, which these recipes leave open: {@code RecipeLevel.IGNORE}). So the 1.12.2 machines are
 * kept and the 1.7.10 recipes (its XML configs and what other mods sent it) are registered with them, unless 1.12.2 has its own recipe for the same
 * thing. An input keeps every ore dictionary alternative, and its "any damage" setting.
 *
 * <p>Deliberate difference: an enchantment's experience cost follows the 1.12.2 Enchanter's own rule (from the enchantment's enchantability); the
 * 1.7.10 cost per level has no counterpart in a 1.12.2 recipe.
 */
final class EnderIOMachineMerge {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/EnderIO");
    private static final String OLD = "crazypants.enderio.machine.";
    private static final String NEW = "crazypants.enderio.base.recipe.";

    private final Class<?> recipe = need(NEW + "Recipe");
    private final Class<?> input = need(NEW + "RecipeInput");
    private final Class<?> anyInput = need(NEW + "IRecipeInput");
    private final Class<?> thingsInput = need(NEW + "ThingsRecipeInput");
    private final Class<?> machineInput = need(NEW + "MachineRecipeInput");
    private final Class<?> output = need(NEW + "RecipeOutput");
    private final Class<?> bonus = need(NEW + "RecipeBonusType");
    private final Class<?> things = need("com.enderio.core.common.util.stackable.Things");
    private final Class<?> list = need("com.enderio.core.common.util.NNList");
    private final Object ignore = constant(need(NEW + "RecipeLevel"), "IGNORE");
    private final Object registry = LegacyAccess.getStatic(need(NEW + "MachineRecipeRegistry"), "instance");
    private int added, kept, left;

    private EnderIOMachineMerge() {}

    static void apply() {
        if (SideBySide.older(OLD + "crusher.CrusherRecipeManager") == null || SideBySide.newer(NEW + "sagmill.SagMillRecipeManager") == null) return;
        EnderIOMachineMerge m;
        try {
            m = new EnderIOMachineMerge();
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Ender IO 1.7.10 recipes are not merged into 1.12.2: this Ender IO 1.12.2 is not the one the merge knows", e);
            return;
        }
        m.machine("SAG Mill", m::sagMill);
        m.machine("Alloy Smelter", m::alloySmelter);
        m.machine("Slice'n'Splice", m::sliceAndSplice);
        m.machine("Vat", m::vat);
        m.machine("Enchanter", m::enchanter);
        m.machine("Soul Binder", m::soulBinder);
    }

    /** One machine's recipes; a failure ends that machine's merge only, and is logged. */
    private void machine(String name, Runnable merge) {
        added = kept = left = 0;
        try {
            merge.run();
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Merging the Ender IO 1.7.10 {} recipes into 1.12.2 stopped", name, e);
        }
        LOG.info("Ender IO 1.7.10 {} recipes merged into 1.12.2: {} added, {} kept as 1.12.2 has its own, {} left out (no 1.12.2 item or fluid)",
                name, added, kept, left);
    }

    private static Class<?> need(String name) {
        Class<?> c = SideBySide.newer(name);
        if (c == null) throw new IllegalStateException("no class " + name);
        return c;
    }

    private static Object constant(Class<?> enumType, String name) {
        for (Object c : enumType.getEnumConstants()) if (((Enum<?>) c).name().equals(name)) return c;
        throw new IllegalStateException(enumType.getName() + "." + name);
    }

    private static Object older(String manager) {
        Class<?> c = SideBySide.older(OLD + manager);
        if (c == null) throw new IllegalStateException("no class " + OLD + manager);
        return LegacyAccess.invokeStatic(c, "getInstance");
    }

    private static Object newer(String manager) {
        return LegacyAccess.invokeStatic(need(NEW + manager), "getInstance");
    }

    private static List<Object> recipes(Object manager) {
        return new ArrayList<>((Collection<?>) LegacyAccess.invoke(manager, "getRecipes"));
    }

    private static Object[] array(Object recipe, String getter) {
        Object[] a = (Object[]) LegacyAccess.invoke(recipe, getter);
        return a == null ? new Object[0] : a;
    }

    // ------------------------------------------------------------------ machines

    private void sagMill() {
        Object neu = newer("sagmill.SagMillRecipeManager");
        for (Object r : recipes(older("crusher.CrusherRecipeManager"))) {
            Object[] inputs = array(r, "getInputs");
            List<Object> stacks = inputs.length == 1 ? alternatives(inputs[0]) : List.of();
            if (stacks.isEmpty()) {
                left++;
                continue;
            }
            // one recipe per item the input stands for: the 1.12.2 mill may have its own for some of them
            for (Object stack : stacks) {
                if (LegacyAccess.invoke(neu, "getRecipeForInput", ignore, stack) != null) {
                    kept++;
                    continue;
                }
                add(neu, recipe(r, List.of(itemInput(inputs[0], List.of(stack)))));
            }
        }
    }

    private void alloySmelter() {
        Object neu = newer("alloysmelter.AlloyRecipeManager");
        for (Object r : recipes(older("alloy.AlloyRecipeManager"))) {
            List<Object> inputs = freeInputs(neu, r);
            if (inputs == null) continue;
            Object made = SideBySide.newerStack(LegacyAccess.invoke(r, "getOutput"));
            if (made == null) {
                left++;
                continue;
            }
            Object[] outputs = array(r, "getOutputs");
            float xp = outputs.length == 0 ? 0F : Mc.callFloat(outputs[0], "getExperiance");
            // not "deduplicated": that splits a recipe into one for every combination of its ore dictionary alternatives
            LegacyAccess.invoke(neu, "addRecipe", false, list(inputs), made, Mc.callInt(r, "getEnergyRequired"), xp, ignore);
            added++;
        }
    }

    private void sliceAndSplice() {
        Object neu = newer("slicensplice.SliceAndSpliceRecipeManager");
        for (Object r : recipes(older("slicensplice.SliceAndSpliceRecipeManager"))) {
            List<Object> inputs = freeInputs(neu, r);
            if (inputs != null) add(neu, recipe(r, inputs));
        }
    }

    /** The recipe's inputs for 1.12.2; null (and counted) when one has no 1.12.2 item, or 1.12.2 has its own recipe for them. */
    private List<Object> freeInputs(Object neu, Object r) {
        List<Object> inputs = new ArrayList<>();
        List<Object> probe = new ArrayList<>();
        for (Object in : array(r, "getInputs")) {
            List<Object> stacks = alternatives(in);
            if (stacks.isEmpty()) {
                left++;
                return null;
            }
            inputs.add(itemInput(in, stacks));
            probe.add(LegacyAccess.newInstance(machineInput, Math.max(0, Mc.callInt(in, "getSlotNumber")), stacks.get(0)));
        }
        if (inputs.isEmpty()) {
            left++;
            return null;
        }
        if (LegacyAccess.invoke(neu, "getRecipeForInputs", ignore, list(probe)) != null) {
            kept++;
            return null;
        }
        return inputs;
    }

    private void vat() {
        Object neu = newer("vat.VatRecipeManager");
        Set<String> known = new HashSet<>();
        for (Object r : recipes(neu)) known.add(vatKey(r));
        for (Object r : recipes(older("vat.VatRecipeManager"))) {
            List<Object> inputs = new ArrayList<>();
            for (Object in : array(r, "getInputs")) {
                if (Mc.callBool(in, "isFluid")) {
                    Object fluid = newerFluid(LegacyAccess.invoke(in, "getFluidInput"));
                    inputs.add(fluid == null ? null : LegacyAccess.newInstance(input, fluid, Mc.callFloat(in, "getMulitplier")));
                } else {
                    // an item the vat takes in place of others (each its own multiplier): one without a 1.12.2 item is only not offered
                    List<Object> stacks = alternatives(in);
                    if (!stacks.isEmpty()) inputs.add(itemInput(in, stacks));
                }
            }
            Object made = inputs.contains(null) ? null : recipe(r, inputs);
            if (made != null && known.contains(vatKey(made))) kept++;
            else add(neu, made);
        }
    }

    /** A vat recipe by its fluids: what goes in and what comes out. */
    private static String vatKey(Object recipe) {
        StringBuilder key = new StringBuilder();
        for (Object in : array(recipe, "getInputs")) {
            if (Mc.callBool(in, "isFluid")) key.append(SideBySide.fluidName(LegacyAccess.invoke(in, "getFluidInput"))).append('>');
        }
        for (Object out : array(recipe, "getOutputs")) {
            if (Mc.callBool(out, "isFluid")) key.append(SideBySide.fluidName(LegacyAccess.invoke(out, "getFluidOutput")));
        }
        return key.toString();
    }

    /** An enchantment the 1.12.2 Enchanter has no recipe for. Enchantments match by their translation key (vanilla's are the same in both versions). */
    private void enchanter() {
        Class<?> enchanterRecipe = need(NEW + "enchanter.EnchanterRecipe");
        Set<Object> known = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Object r : newerMachine("ENCHANTER").values()) known.add(LegacyAccess.invoke(r, "getEnchantment"));
        for (Object r : recipes(older("enchanter.EnchanterRecipeManager"))) {
            Object enchantment = newerEnchantment(LegacyAccess.invoke(r, "getEnchantment"));
            Object in = LegacyAccess.invoke(r, "getInput");
            List<Object> stacks = enchantment == null || in == null ? List.of() : alternatives(in);
            if (stacks.isEmpty()) {
                Object old = LegacyAccess.invoke(r, "getEnchantment");
                leave("enchanter " + (old == null ? "nothing" : LegacyAccess.invoke(old, "getName")) + (enchantment == null ? ", no enchantment" : ", no item"));
                continue;
            }
            if (!known.add(enchantment)) {
                kept++;
                continue;
            }
            int perLevel = Math.max(1, Mc.callInt(r, "getItemsPerLevel"));
            LegacyAccess.invoke(registry, "registerRecipe",
                    LegacyAccess.newInstance(enchanterRecipe, ignore, things(stacks), perLevel, enchantment, 1.0D));
            added++;
        }
    }

    /** Counts a recipe that has no 1.12.2 form, and notes which one for the debug log. */
    private void leave(String what) {
        left++;
        LOG.debug("left out: {}", what);
    }

    private static Object newerEnchantment(Object older) {
        if (older == null) return null;
        String key = String.valueOf(LegacyAccess.invoke(older, "getName")); // Ender IO's own differ in case only (soulBound, soulbound)
        for (Object e : (Iterable<?>) Mc.V1_12_2.stat("net.minecraft.enchantment.Enchantment", "REGISTRY")) {
            if (e != null && key.equalsIgnoreCase(String.valueOf(LegacyAccess.invoke(e, "getName")))) return e;
        }
        return null;
    }

    /**
     * A plain recipe (an item and a captured soul make an item; what other mods add) whose output the 1.12.2 Soul Binder does not make. Ender IO's
     * own special recipes (spawners, reanimation, crystals) exist in 1.12.2 already.
     */
    private void soulBinder() {
        Set<String> made = new HashSet<>();
        for (Object r : newerMachine("SOULBINDER").values()) {
            if (LegacyAccess.hasMethod(r.getClass(), "getOutputStack", 0)) made.add(itemKey(LegacyAccess.invoke(r, "getOutputStack")));
        }
        Class<?> basic = need(NEW + "soul.BasicSoulBinderRecipe");
        Class<?> location = Mc.V1_12_2.cls("net.minecraft.util.ResourceLocation");
        Set<String> own = Set.copyOf(made);
        for (Object r : olderRecipes(OLD + "soul.BasicSoulBinderRecipe")) {
            Object in = SideBySide.newerStack(LegacyAccess.invoke(r, "getInputStack"));
            Object out = SideBySide.newerStack(LegacyAccess.invoke(r, "getOutputStack"));
            if (in == null || out == null) {
                left++;
                continue;
            }
            if (own.contains(itemKey(out))) {
                kept++;
                continue;
            }
            List<?> souls = (List<?>) LegacyAccess.invoke(r, "getSupportedSouls");
            Object names = Array.newInstance(location, souls.size());
            for (int i = 0; i < souls.size(); i++) Array.set(names, i, LegacyAccess.newInstance(location, SoulNames.id(String.valueOf(souls.get(i)))));
            LegacyAccess.invoke(registry, "registerRecipe", LegacyAccess.newInstance(basic, in, out, Mc.callInt(r, "getEnergyRequired"),
                    Mc.callInt(r, "getExperienceLevelsRequired"), "legacyconnector_1710_" + LegacyAccess.invoke(r, "getUid"), ignore, names));
            added++;
        }
    }

    private static String itemKey(Object legacyStack) {
        ItemStack s = Mc.modern(legacyStack);
        return s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    /** A 1.12.2 machine's recipes by uid. */
    private Map<?, ?> newerMachine(String machine) {
        return (Map<?, ?>) LegacyAccess.invoke(registry, "getRecipesForMachine", LegacyAccess.getStatic(registry.getClass(), machine));
    }

    /** Every 1.7.10 machine recipe of exactly this class, from its registry (maps by machine name, then uid). */
    private static List<Object> olderRecipes(String type) {
        Class<?> wanted = SideBySide.older(type);
        Class<?> owner = SideBySide.older(OLD + "MachineRecipeRegistry");
        if (wanted == null || owner == null) throw new IllegalStateException("no class " + type);
        Object registry = LegacyAccess.getStatic(owner, "instance");
        List<Object> out = new ArrayList<>();
        for (Field f : owner.getDeclaredFields()) {
            if (!Map.class.isAssignableFrom(f.getType()) || Modifier.isStatic(f.getModifiers())) continue;
            for (Object perMachine : ((Map<?, ?>) LegacyAccess.getField(registry, f.getName())).values()) {
                if (!(perMachine instanceof Map<?, ?> byUid)) continue;
                for (Object r : byUid.values()) if (r != null && r.getClass() == wanted) out.add(r);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ conversion

    private void add(Object manager, Object recipe) {
        if (recipe == null) {
            left++;
            return;
        }
        LegacyAccess.invoke(manager, "addRecipe", recipe);
        added++;
    }

    /** A 1.12.2 recipe with the old one's outputs, energy and bonus type, open to every machine tier; null if an output has no 1.12.2 form. */
    private Object recipe(Object old, List<Object> inputs) {
        List<Object> outputs = new ArrayList<>();
        for (Object out : array(old, "getOutputs")) {
            Object o = output(out);
            if (o == null) return null;
            outputs.add(o);
        }
        Object kind = constant(bonus, ((Enum<?>) LegacyAccess.invoke(old, "getBonusType")).name());
        return LegacyAccess.newInstance(recipe, typed(anyInput, inputs), typed(output, outputs), Mc.callInt(old, "getEnergyRequired"), kind, ignore);
    }

    private Object output(Object out) {
        if (Mc.callBool(out, "isFluid")) {
            Object fluid = newerFluid(LegacyAccess.invoke(out, "getFluidOutput"));
            return fluid == null ? null : LegacyAccess.newInstance(output, fluid);
        }
        Object stack = SideBySide.newerStack(LegacyAccess.invoke(out, "getOutput"));
        return stack == null ? null : LegacyAccess.newInstance(output, stack, Mc.callFloat(out, "getChance"), Mc.callFloat(out, "getExperiance"));
    }

    /** The 1.12.2 input for the items an old input stands for, with its count, slot and multiplier. */
    private Object itemInput(Object old, List<Object> stacks) {
        float multiplier = Mc.callFloat(old, "getMulitplier");
        int slot = Mc.callInt(old, "getSlotNumber");
        Object first = stacks.get(0);
        if (stacks.size() == 1) return LegacyAccess.newInstance(input, first, !SideBySide.anyDamage(first), multiplier, slot);
        return LegacyAccess.newInstance(thingsInput, things(stacks), Math.max(1, Mc.count(first)), slot, multiplier);
    }

    private Object things(List<Object> stacks) {
        Object out = LegacyAccess.newInstance(things);
        for (Object s : stacks) LegacyAccess.invoke(out, "add", s);
        return out;
    }

    /**
     * The 1.12.2 stacks an old input stands for: its ore dictionary alternatives (each in any damage value where the ore dictionary says so), or its
     * one item, in any damage value when the input ignores it ({@code useMeta}).
     */
    private static List<Object> alternatives(Object old) {
        List<Object> out = new ArrayList<>();
        Object[] ores = (Object[]) LegacyAccess.invoke(old, "getEquivelentInputs");
        if (ores != null && ores.length > 0) {
            for (Object s : ores) {
                if (s == null) continue;
                if (SideBySide.anyDamage(s)) out.addAll(SideBySide.newerOfAnyDamage(s));
                else addIfAny(out, SideBySide.newerStack(s));
            }
            return out;
        }
        Object one = LegacyAccess.invoke(old, "getInput");
        if (one == null) return out;
        if (!Mc.getBool(old, "useMeta")) out.addAll(SideBySide.newerOfAnyDamage(one));
        else addIfAny(out, SideBySide.newerStack(one));
        return out;
    }

    private static void addIfAny(List<Object> out, Object stack) {
        if (stack != null) out.add(stack);
    }

    private static Object newerFluid(Object olderStack) {
        String name = SideBySide.fluidName(olderStack);
        Object fluid = name.isEmpty() ? null : SideBySide.newerFluid(FluidNames.machine(name));
        return fluid == null ? null : SideBySide.newerFluidStack(fluid, SideBySide.amount(olderStack));
    }

    private Object list(List<Object> entries) {
        @SuppressWarnings("unchecked") List<Object> out = (List<Object>) LegacyAccess.newInstance(list);
        out.addAll(entries);
        return out;
    }

    private static Object typed(Class<?> type, List<Object> entries) {
        Object out = Array.newInstance(type, entries.size());
        for (int i = 0; i < entries.size(); i++) Array.set(out, i, entries.get(i));
        return out;
    }
}
