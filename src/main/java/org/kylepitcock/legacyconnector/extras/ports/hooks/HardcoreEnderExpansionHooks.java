/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/HardcoreEnderExpansionHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.kylepitcock.legacyconnector.api.LegacyBlocks;
import org.kylepitcock.legacyconnector.api.LegacyWorlds;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/** MOD-SPECIFIC: runtime side of the Hardcore Ender Expansion fixes ({@code loader/.../compat/ports/HardcoreEnderExpansionFixes}). */
public final class HardcoreEnderExpansionHooks {
    private static final Mc MC = Mc.V1_7_10;

    private HardcoreEnderExpansionHooks() {}

    // ------------------------------------------------------------------ Death flower

    /** The enderman limit of the current spawn step, rolled at its first attempt (the server thread runs one step at a time). */
    private static final ThreadLocal<int[]> DEATH_FLOWER_ROLL = ThreadLocal.withInitial(() -> new int[1]);

    /**
     * BlockDeathFlower.updateFlowerLogic: the random part of the limit {@code decay / 3 + rand(decay / 2)}, rolled once per spawn step.
     * 1.7.10 rolled it again at every attempt.
     */
    public static int deathFlowerRoll(java.util.Random random, int bound, int attempt) {
        int[] roll = DEATH_FLOWER_ROLL.get();
        if (attempt == 0) roll[0] = random.nextInt(bound);
        return roll[0];
    }

    // ------------------------------------------------------------------ Charms

    /** Charm of Agility: the speed bonus is the summed (spd - 1) of the active charms (1.15 gives +15%). */
    public static float charmSpeedBonus(float[] values) {
        float sum = 0.0F;
        for (float v : values) sum += v - 1.0F;
        return sum;
    }

    /** Charm of Digestive Recover: heals value x hunger bars (nutrition / 2) for every active charm. */
    public static float charmDigestive(float[] values, float nutrition) {
        float sum = 0.0F;
        for (float v : values) sum += v * nutrition / 2.0F;
        return sum;
    }

    // ------------------------------------------------------------------ Ender Eye, Ender Demon

    /** EntityMiniBossEnderEye.readEntityFromNBT: the saved sleep state; an eye saved before the fix (no key) sleeps, as a new one does. */
    public static boolean eyeAsleep(Object tag) {
        return tag == null || !Mc.callBool(tag, "hasKey", "Asleep") || Mc.callBool(tag, "getBoolean", "Asleep");
    }

    /** EntityBossEnderDemon.onDeathUpdate: the death counter runs on the client too (the server counts it in the mod's own code). */
    public static void demonClientDeathTick(Object self) {
        // EntityLivingBase.deathTime is the modern entity's
        if (!(Mc.entity(self) instanceof LivingEntity demon) || !MC.is(self, "net.minecraft.entity.EntityLivingBase")) return;
        if (!demon.level().isClientSide()) return;
        demon.deathTime++;
    }

    // ------------------------------------------------------------------ Dragon egg, energy release

    /**
     * BlockDragonEggCustom.teleportNearby: the material of a candidate spot, or rock for a spot outside the world's build height or past its
     * border, so the egg never teleports where it cannot be placed (1.7.10 deleted it there).
     */
    public static Object eggSpotMaterial(Object pos, Object world) {
        int x = (Integer) Reflect.get(pos, "x"), y = (Integer) Reflect.get(pos, "y"), z = (Integer) Reflect.get(pos, "z");
        if (y < LegacyWorlds.bottomY(world) || y > (LegacyWorlds.topY(world) - 1)) return rock();
        net.minecraft.world.level.Level level = MC.liveLevel(world);
        if (level != null && !level.getWorldBorder().isWithinBounds(new net.minecraft.core.BlockPos(x, y, z))) return rock();
        return Mc.call(Mc.call(world, "getBlock", x, y, z), "getMaterial");
    }

    private static Object rock() {
        return MC.stat("net.minecraft.block.material.Material", "rock");
    }

    /**
     * EntityBlockFallingDragonEgg.onUpdate, before the egg is set where it landed: a block there that the egg cannot simply replace (a
     * torch, a slab, a rail) is broken with its drops, as a player breaking it would get them. 1.7.10 overwrote it without a drop.
     */
    public static void eggLanding(Object pos, Object world) {
        if (pos == null || world == null || Mc.isRemote(world)) return;
        ServerLevel level = MC.serverLevel(world);
        if (level == null) return;
        int x = (Integer) Reflect.get(pos, "x"), y = (Integer) Reflect.get(pos, "y"), z = (Integer) Reflect.get(pos, "z");
        var at = new net.minecraft.core.BlockPos(x, y, z);
        if (!level.isInWorldBounds(at)) return;
        var state = level.getBlockState(at);
        if (state.isAir() || state.canBeReplaced() || state.is(net.minecraft.world.level.block.Blocks.DRAGON_EGG)
                || state.is(net.minecraft.world.level.block.Blocks.MOVING_PISTON) || state.getDestroySpeed(level, at) < 0.0F) return;
        if (Mc.call(world, "getBlock", x, y, z) == MC.stat("net.minecraft.init.Blocks", "dragon_egg")) return;
        level.destroyBlock(at, true);
    }

    /** EnergyChunkData.onUpdate: the released corrupted energy goes only into air (the spot is now in the chunk itself, not near the origin). */
    public static boolean energyRelease(Object pos, Object world, Object block, int meta) {
        int x = (Integer) Reflect.get(pos, "x"), y = (Integer) Reflect.get(pos, "y"), z = (Integer) Reflect.get(pos, "z");
        if (world == null || !Mc.callBool(world, "isAirBlock", x, y, z)) return false;
        return Mc.callBool(world, "setBlock", x, y, z, block, meta, 3);
    }

    // ------------------------------------------------------------------ Scorching Pickaxe

    /** canHarvestBlock: also every block a pickaxe mines (1.7.10 Forge knew the pickaxe level of only some blocks). */
    public static boolean scorchingHarvest(boolean original, Object block) {
        if (original || block == null) return original;
        try {
            var modern = LegacyBlocks.fromLegacy(block, 0).orElse(null);
            return modern != null && modern.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** getDigSpeed: ravaged smooth and glowing bricks mine at 16x, like ravaged bricks. */
    public static float scorchingSpeed(float original, Object block, Object smooth, Object glow) {
        return block != null && (block == smooth || block == glow) ? 16.0F : original;
    }

    // ------------------------------------------------------------------ Enhanced brewing stand

    /** decrStackSize: takes {@code amount} from the slot and leaves the rest (1.7.10 took the whole stack). */
    public static Object brewingDecr(Object self, int slot, int amount) {
        if (!MC.is(self, "net.minecraft.inventory.IInventory")) return null;
        Object stack = Mc.call(self, "getStackInSlot", slot);
        if (stack == null) return null;
        if (Mc.count(stack) <= amount) {
            Mc.call(self, "setInventorySlotContents", slot, null);
            Mc.call(self, "markDirty");
            return stack;
        }
        Object part = Mc.call(stack, "splitStack", amount);
        if (Mc.count(stack) <= 0) Mc.call(self, "setInventorySlotContents", slot, null);
        Mc.call(self, "markDirty");
        return part;
    }

    /** isItemValidForSlot: the powder slot (4) takes only end powder, as in the GUI (the vanilla check let potions and bottles in). */
    public static boolean brewingSlotValid(boolean original, int slot, Object stack, Object endPowder) {
        if (slot == 4) return stack != null && Mc.item(stack) == endPowder;
        return original;
    }
}
