/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/SimplyJetpacksHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import net.minecraft.world.entity.Entity;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/**
 * MOD-SPECIFIC: runtime side of the Simply Jetpacks fixes ({@code loader/.../compat/ports/SimplyJetpacksFixes}). Legacy objects come in and go
 * out as {@code Object} (see {@code patching/HookCalls}).
 */
public final class SimplyJetpacksHooks {
    private static final Mc MC = Mc.V1_7_10;
    private SimplyJetpacksHooks() {}

    /** Entity id of the client player the jetpack keys were last sent for (a respawn or dimension change makes a new player). */
    private static volatile int keyPlayer = Integer.MIN_VALUE;

    /**
     * Replaces {@code target.dropEquipment(true, 3)} when a jetpack is put on a zombie or skeleton: drops only the chest piece being
     * replaced (1.7.10 dropped copies of the whole gear, which the mob kept).
     */
    public static void dropReplacedChest(Object target, boolean recentlyHit, int looting) {
        if (target == null) return;
        Entity modern = Mc.entity(target); // the target's worldObj is the level its modern entity is in
        if (modern == null || modern.level().isClientSide()) return;
        Object chest = Mc.call(target, "getEquipmentInSlot", 3);
        if (chest != null && Mc.count(chest) > 0) Mc.call(target, "entityDropItem", Mc.call(chest, "copy"), 0.0F);
    }

    /** Whether a jetpack user steers by keys (players and every non-mob: they never fly on their own); mobs always "hold" fly. */
    public static boolean notMob(Object user) {
        return !MC.is(user, "net.minecraft.entity.EntityLiving");
    }

    /**
     * {@code lastFlyState} as the key handler compares it: the opposite of the current state once the client player changed, so the
     * held keys are sent to the new player at once.
     */
    public static boolean lastFlyState(boolean last, Object player, boolean now) {
        if (!MC.is(player, "net.minecraft.entity.Entity")) return last;
        int id = Mc.callInt(player, "getEntityId");
        if (id == keyPlayer) return last;
        keyPlayer = id;
        return !now;
    }

    /** The y below which emergency hover catches a falling user: 5 under the world's floor (1.7.10: -5, its floor being 0). */
    public static double voidY(Object user) {
        Entity e = Mc.entity(user);
        if (e != null) return e.level().getMinBuildHeight() - 5.0;
        return -5.0;
    }

    /**
     * PackBase.chargeInventory: equipment slot {@code slot} of the wearer for the charger loop, which now runs to 5: 0-4 are 1.7.10's held
     * item and armor, 5 the offhand 1.21 added (the charger's rule is "held items").
     */
    public static Object chargeSlot(Object user, int slot) {
        if (user == null) return null;
        if (slot < 5) return Mc.call(user, "getEquipmentInSlot", slot);
        return Mc.entity(user) instanceof net.minecraft.world.entity.LivingEntity living ? MC.stack(living.getOffhandItem()) : null;
    }

    /** The world's build top (for the mob jetpack cut-off, 1.7.10's {@code getActualHeight()}, 256 in the overworld). */
    public static int buildTop(Object world) {
        if (world == null) return 256;
        net.minecraft.world.level.Level level = MC.liveLevel(world);
        return level != null ? level.getMaxBuildHeight() : Mc.callInt(world, "getActualHeight");
    }
}
