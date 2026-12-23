package org.kylebeep.legacyconnector.extras.machines;

import net.minecraft.world.item.ItemStack;
import org.kylebeep.legacyconnector.api.LegacyApi;
import org.kylebeep.legacyconnector.api.LegacyItems;
import org.kylebeep.legacyconnector.api.LegacyVersion;

/** Stack conversion for the 1.7.10 machine adapters, through the addon API only (legacy stacks stay opaque objects). */
final class Stacks1710 {
    private Stacks1710() {}

    /** A legacy stack of a copy of the modern one (a 1.7.10 stack is a live view, so the caller's stack is never changed); null for an empty one. */
    static Object legacy(ItemStack modern) {
        return modern == null || modern.isEmpty() ? null : LegacyItems.toLegacy(modern.copy(), LegacyVersion.V1_7_10);
    }

    /** A modern copy of a legacy stack ({@link ItemStack#EMPTY} for null or an empty one). */
    static ItemStack modern(Object legacy) {
        return legacy == null ? ItemStack.EMPTY : LegacyItems.fromLegacy(legacy).copy();
    }

    /** A class of a hosted legacy mod by its declared id or NeoForge id; null when the mod or the class is absent. */
    static Class<?> cls(String modId, String name) {
        try {
            return LegacyApi.classOf(modId, name).orElse(null);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }
}
