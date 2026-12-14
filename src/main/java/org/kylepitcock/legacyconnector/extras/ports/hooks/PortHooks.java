/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/PortHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.kylepitcock.legacyconnector.api.LegacyItems;
import org.kylepitcock.legacyconnector.api.LegacyVersion;
import org.kylepitcock.legacyconnector.api.LegacyWorlds;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/**
 * Runtime helpers shared by the port fixes of several mods ({@code loader/.../compat/ports}). Legacy objects (1.7.10 worlds, players,
 * inventories and stacks) come in and go out as {@code Object}: see {@code patching/HookCalls}.
 */
public final class PortHooks {
    private static final Mc MC = Mc.V1_7_10;
    private static final String STACK = "net.minecraft.item.ItemStack";

    private PortHooks() {}

    /** The highest y of the command sender's world (255 in 1.7.10). */
    public static int topY(Object sender) {
        Object w = sender == null ? null : Mc.call(sender, "getEntityWorld");
        return w == null ? 255 : (LegacyWorlds.topY(w) - 1);
    }

    /** {@code random.nextInt(bound)} that never throws for a bound below 1 (a config value of 0). */
    public static int nextInt(java.util.Random random, int bound) {
        return random.nextInt(Math.max(1, bound));
    }

    /** Two stacks of the same item, damage and NBT (a mod compared them with {@code equals}, which is identity). */
    public static boolean sameStack(Object a, Object b) {
        if (a == b) return true;
        if (!MC.is(a, STACK) || !MC.is(b, STACK)) return false;
        return Mc.callBool(a, "isItemEqual", b) && Boolean.TRUE.equals(MC.callStatic(STACK, "areItemStackTagsEqual", a, b));
    }

    /** What a used-up fuel or ingredient leaves in its slot: its container item (a lava bucket's empty bucket), or null. */
    public static Object containerLeft(Object used) {
        Object item = Mc.item(used);
        if (item == null || !Mc.callBool(item, "hasContainerItem", used)) return null;
        return Mc.call(item, "getContainerItem", used);
    }

    /** Gives a stack to the player, dropping what does not fit. */
    public static void give(Object player, Object stack) {
        if (stack == null || Mc.count(stack) <= 0 || player == null) return;
        if (!Mc.callBool(Mc.get(player, "inventory"), "addItemStackToInventory", stack) || Mc.count(stack) > 0) {
            Mc.call(player, "dropPlayerItemWithRandomChoice", stack, false);
        }
    }

    /** Returns slot {@code slot} of a container's inventory to the player when the screen closes. */
    public static void returnSlot(Object inventory, Object player, int slot) {
        if (!MC.is(inventory, "net.minecraft.inventory.IInventory") || player == null) return;
        Entity modern = Mc.entity(player); // the player's worldObj is the level its modern player is in
        if (modern == null || modern.level().isClientSide()) return;
        give(player, Mc.call(inventory, "getStackInSlotOnClosing", slot));
    }

    /**
     * A particle a mod spawned on the server, where 1.7.10 dropped it (the server's world listeners draw nothing): sent to the players
     * nearby, as the mod meant. On the client it is spawned as before.
     */
    public static void particle(Object world, String name, double x, double y, double z, double vx, double vy, double vz) {
        if (world == null) return;
        ServerLevel level = Mc.isRemote(world) ? null : MC.serverLevel(world);
        if (level == null) {
            Mc.call(world, "spawnParticle", name, x, y, z, vx, vy, vz);
            return;
        }
        var p = LegacyWorlds.particle(name, LegacyVersion.V1_7_10, vx, vy, vz);
        if (p == null) return;
        // count 0: the deltas are the particle's velocity, as World.spawnParticle took them
        level.sendParticles(p, x, y, z, 0, vx, vy, vz, 1.0);
    }

    /**
     * {@code inventory.addItemStackToInventory(stack)} that drops on the server what does not fit (a mod handed a stack to a full inventory and
     * deleted the rest). Always true, as the stack is handled.
     */
    public static boolean addOrDrop(Object inventory, Object stack) {
        if (stack == null || inventory == null) return true;
        boolean added = Mc.callBool(inventory, "addItemStackToInventory", stack);
        Object player = Mc.get(inventory, "player");
        if ((!added || Mc.count(stack) > 0) && player != null) {
            Entity modern = Mc.entity(player);
            if (modern != null && !modern.level().isClientSide()) Mc.call(player, "dropPlayerItemWithRandomChoice", stack, false);
        }
        return true;
    }

    /**
     * {@code inventory.getCurrentItem()} for a check made while a block is removed: when the hand is empty because the break just used up the
     * tool, the tool as it was when the break started (same player, same tick; {@link LegacyItems#breakingTool}).
     */
    public static Object heldOrBreaking(Object inventory) {
        if (inventory == null) return null;
        Object held = Mc.call(inventory, "getCurrentItem");
        Object player = Mc.get(inventory, "player");
        if (held != null || player == null) return held;
        Player modern = Mc.player(player);
        if (modern == null) return null;
        net.minecraft.world.item.ItemStack before = LegacyItems.breakingTool(modern);
        return before.isEmpty() ? null : MC.stack(before.copy());
    }

    /** {@code value} limited to [-limit, limit]. */
    public static double clampAbs(double value, double limit) {
        return Math.max(-limit, Math.min(limit, value));
    }

    /** Calls {@code self.method(stack)} unless the player is in creative mode (a tool that used its energy or charge in creative too). */
    public static void unlessCreative(Object self, Object stack, Object player, String method) {
        if (player != null && creative(player)) return;
        Reflect.call(self, method, MC.cls(STACK), stack);
    }

    /** A legacy player's {@code capabilities.isCreativeMode} as the layer answers it: creative or spectator. */
    static boolean creative(Object legacyPlayer) {
        Player p = Mc.player(legacyPlayer);
        return p != null && (p.getAbilities().instabuild || p.isSpectator());
    }
}
