/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/RedstoneArmoryHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/**
 * MOD-SPECIFIC: runtime side of the Redstone Armory fixes ({@code loader/.../compat/ports/RedstoneArmoryFixes}). Legacy objects come in and go
 * out as {@code Object} (see {@code patching/HookCalls}).
 */
public final class RedstoneArmoryHooks {
    private static final Mc MC = Mc.V1_7_10;
    private static final String ENERGY_ITEM = "cofh.api.energy.IEnergyContainerItem";
    private static final ConcurrentHashMap<Class<?>, Field> DAMAGE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Class<?>, Method> USE_ENERGY = new ConcurrentHashMap<>();

    private RedstoneArmoryHooks() {}

    /** Gelid digger constructors: also set the Flux tool's own {@code damage}, the one its hit and attributes read. */
    public static void toolDamage(Object tool, int damage) {
        Field f = DAMAGE.computeIfAbsent(tool.getClass(), cls -> {
            for (Class<?> c = cls.getSuperclass(); c != null; c = c.getSuperclass()) {
                try {
                    Field found = c.getDeclaredField("damage");
                    if (found.getType() != int.class) continue;
                    found.setAccessible(true);
                    return found;
                } catch (NoSuchFieldException e) {
                    // look further up
                }
            }
            throw new IllegalStateException("no inherited damage field in " + cls.getName());
        });
        try {
            f.setInt(tool, damage);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Enderium armour: its own flux properties where the Flux armour returned the shared ones. */
    public static Object ownFlux(Object result, Object base, Object own) {
        return result == base && own != null ? own : result;
    }

    /** TileInvisible: the same-sized player box, centred on the block (it ran from the block's corner to +size). */
    public static Object centredBox(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = (x2 - x1 - 1) / 2, dy = (y2 - y1 - 1) / 2, dz = (z2 - z1 - 1) / 2;
        return MC.callStatic("net.minecraft.util.AxisAlignedBB", "getBoundingBox", x1 - dx, y1 - dy, z1 - dz, x2 - dx, y2 - dy, z2 - dz);
    }

    /** Gelid pickaxe, sneaking: a plain break that still pays the tool's energy (unless creative). Returns false: the break goes on. */
    public static boolean sneakBreak(Object tool, Object stack, Object player) {
        if (player != null && !PortHooks.creative(player)) {
            Method m = USE_ENERGY.computeIfAbsent(tool.getClass(), cls -> {
                for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
                    try {
                        Method found = c.getDeclaredMethod("useEnergy", MC.cls("net.minecraft.item.ItemStack"), boolean.class);
                        found.setAccessible(true);
                        return found;
                    } catch (NoSuchMethodException e) {
                        // look further up
                    }
                }
                throw new IllegalStateException("no useEnergy in " + cls.getName());
            });
            try {
                m.invoke(tool, stack, false);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return false;
    }

    /** Fluxed Potahoe: pays {@code cost} only when the hoe tilled (and not in creative). */
    public static boolean potahoePay(boolean tilled, Object hoe, Object stack, Object player, int cost) {
        if (tilled && MC.is(hoe, ENERGY_ITEM) && player != null && !PortHooks.creative(player)) {
            Mc.call(hoe, "extractEnergy", stack, cost, false);
        }
        return tilled;
    }

    /** Fluxed Potahoe onUpdate: an empty hoe held by a player becomes two baked potatoes, dropped when they do not fit. */
    public static void potahoeUpdate(Object hoe, Object stack, Object world, Object holder, int slot, boolean held) {
        if (world == null || Mc.isRemote(world) || !MC.is(hoe, ENERGY_ITEM) || !MC.is(holder, "net.minecraft.entity.player.EntityPlayer")) return;
        if (Mc.callInt(hoe, "getEnergyStored", stack) > 0) return;
        Mc.call(Mc.get(holder, "inventory"), "decrStackSize", slot, 1);
        PortHooks.give(holder, MC.make("net.minecraft.item.ItemStack", MC.stat("net.minecraft.init.Items", "baked_potato"), 2));
    }

    /** Redstone boots: sets the block only where there is air. */
    public static boolean setIfAir(Object world, int x, int y, int z, Object block) {
        return Mc.callBool(world, "isAirBlock", x, y, z) && Mc.callBool(world, "setBlock", x, y, z, block);
    }
}
