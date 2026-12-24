package org.kylebeep.legacyconnector.extras.legacy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.kylebeep.legacyconnector.extras.twins.TwinResults;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One mod installed in its 1.7.10 and its 1.12.2 version: the classes of either (see {@link #names}), and 1.7.10 stacks and fluids as the 1.12.2 version sees them. An item both versions have is the
 * 1.12.2 one ({@code version_twins}).
 */
public final class SideBySide {
    /** The damage value that stands for any (both versions' {@code OreDictionary.WILDCARD_VALUE}). */
    public static final int ANY = Short.MAX_VALUE;
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnectorExtras/SideBySide");
    private static final String STACK = "net.minecraft.item.ItemStack";
    private static final String FLUID_STACK = "net.minecraftforge.fluids.FluidStack";
    /** Damage values looked through for an item's subtypes (1.7.10's block items have 16, items rarely more than this). */
    private static final int SUBTYPES = 256;

    private SideBySide() {}

    /** The 1.7.10 mod's class, or null. */
    public static Class<?> older(String name) {
        return find("1_7_10", name);
    }

    /** The 1.12.2 mod's class, or null. */
    public static Class<?> newer(String name) {
        return find("1_12_2", name);
    }

    /**
     * The names a class of that version may have, in the order to try them. Legacy Connector moves a package both versions define to {@code v<version>}
     * (one version keeps the plain name, so a moved copy comes first), and a whole library that clashes with another copy to {@code sbs_<version>}.
     */
    static List<String> names(String version, String name) {
        return java.util.Arrays.stream(prefixes(version)).map(p -> p + name).toList();
    }

    /** The package prefixes behind {@link #names}, for code that takes several classes from the same place. */
    private static String[] prefixes(String version) {
        return new String[] {"legacyconnector_relocated.v" + version + ".", "legacyconnector_relocated.sbs_" + version + ".", ""};
    }

    public static String[] olderPrefixes() {
        return prefixes("1_7_10");
    }

    public static String[] newerPrefixes() {
        return prefixes("1_12_2");
    }

    private static Class<?> find(String version, String name) {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        for (String n : names(version, name)) {
            try {
                return Class.forName(n, true, loader);
            } catch (ClassNotFoundException e) {
                // next name
            } catch (LinkageError e) {
                LOG.warn("{} is there but does not load", n, e);
                return null;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ stacks

    /** The 1.12.2 stack for a 1.7.10 one: the paired 1.12.2 item where there is one; null for an empty stack. */
    public static Object newerStack(Object legacy) {
        return legacy == null ? null : toNewer(Mc.modern(legacy));
    }

    private static Object toNewer(ItemStack modern) {
        if (modern.isEmpty()) return null;
        Object out = Mc.V1_12_2.stack(TwinResults.result(modern.copy()));
        return out == null || Mc.modern(out).isEmpty() ? null : out;
    }

    /**
     * The 1.12.2 stacks for a 1.7.10 item in any damage value, with the given stack's count. An item without subtypes (a tool) is one stack with the
     * damage {@link #ANY}; an item with subtypes is a modern item per subtype, so it is one stack for each.
     */
    public static List<Object> newerOfAnyDamage(Object legacy) {
        Object item = Mc.item(legacy);
        if (item == null) return List.of();
        int count = Math.max(1, Mc.count(legacy));
        Map<Item, ItemStack> subtypes = new LinkedHashMap<>();
        for (int damage = 0; damage < SUBTYPES; damage++) {
            ItemStack modern = Mc.modern(Mc.V1_7_10.make(STACK, item, count, damage));
            // a value the item has no subtype for is its first subtype marked with the value, a worn tool the tool with its wear
            if (modern.isEmpty() || modern.is(Items.BARRIER) || (damage > 0 && !modern.getComponentsPatch().isEmpty())) continue;
            subtypes.putIfAbsent(modern.getItem(), modern);
        }
        List<Object> out = new ArrayList<>();
        for (ItemStack modern : subtypes.values()) {
            Object newer = toNewer(modern);
            if (newer == null) continue;
            out.add(subtypes.size() > 1 ? newer : Mc.V1_12_2.make(STACK, Mc.item(newer), count, ANY));
        }
        return out;
    }

    /** Whether a legacy stack stands for its item in any damage value. */
    public static boolean anyDamage(Object legacy) {
        return legacy != null && Mc.damage(legacy) == ANY;
    }

    // ------------------------------------------------------------------ fluids

    /** The name of a legacy fluid stack's fluid; empty without one. */
    public static String fluidName(Object fluidStack) {
        Object fluid = fluidStack == null ? null : Mc.call(fluidStack, "getFluid");
        return fluid == null ? "" : String.valueOf(Mc.call(fluid, "getName"));
    }

    public static int amount(Object fluidStack) {
        return Mc.getInt(fluidStack, "amount");
    }

    /** The first of these fluids 1.12.2 has, or null. */
    public static Object newerFluid(List<String> names) {
        for (String name : names) {
            Object fluid = Mc.V1_12_2.callStatic("net.minecraftforge.fluids.FluidRegistry", "getFluid", name);
            if (fluid != null) return fluid;
        }
        return null;
    }

    /** A 1.12.2 fluid stack. */
    public static Object newerFluidStack(Object newerFluid, int amount) {
        return Mc.V1_12_2.make(FLUID_STACK, newerFluid, amount);
    }
}
