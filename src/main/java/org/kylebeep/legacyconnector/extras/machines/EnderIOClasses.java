package org.kylebeep.legacyconnector.extras.machines;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.extras.legacy.Mc;
import org.kylebeep.legacyconnector.extras.legacy.SideBySide;

/** The recipe classes of one Ender IO version, for its two machine adapters. */
final class EnderIOClasses {
    final boolean newer;
    final Mc mc;
    private Object manager;

    EnderIOClasses(boolean newer) {
        this.newer = newer;
        this.mc = newer ? Mc.V1_12_2 : Mc.V1_7_10;
    }

    /** The machine's recipe manager; null when this version of Ender IO is not installed. */
    Object manager(String olderName, String newerName) {
        if (manager != null) return manager;
        Class<?> c = newer ? SideBySide.newer("crazypants.enderio.base.recipe." + newerName) : SideBySide.older("crazypants.enderio.machine." + olderName);
        return c == null ? null : (manager = LegacyAccess.invokeStatic(c, "getInstance"));
    }

    Class<?> recipeClass(String name) {
        Class<?> c = newer ? SideBySide.newer("crazypants.enderio.base.recipe." + name) : SideBySide.older("crazypants.enderio.machine.recipe." + name);
        if (c == null) throw new IllegalStateException("no Ender IO class " + name);
        return c;
    }

    /** 1.12.2's machine tier "any". */
    Object ignore() {
        return constant(recipeClass("RecipeLevel"), "IGNORE");
    }

    /** 1.12.2's list type. */
    Object list(List<Object> entries) {
        @SuppressWarnings("unchecked") List<Object> out = (List<Object>) LegacyAccess.newInstance(SideBySide.newer("com.enderio.core.common.util.NNList"));
        out.addAll(entries);
        return out;
    }

    /** A legacy stack of a copy of the modern one; null for an empty one. */
    Object legacy(ItemStack modern) {
        if (modern == null || modern.isEmpty()) return null;
        Object out = mc.stack(modern.copy());
        return out == null || Mc.modern(out).isEmpty() ? null : out;
    }

    /** A modern copy ({@link ItemStack#EMPTY} for null). */
    static ItemStack modern(Object legacy) {
        return legacy == null ? ItemStack.EMPTY : Mc.modern(legacy).copy();
    }

    static Object constant(Class<?> enumType, String name) {
        for (Object c : enumType.getEnumConstants()) if (((Enum<?>) c).name().equals(name)) return c;
        throw new IllegalStateException(enumType.getName() + "." + name);
    }
}
