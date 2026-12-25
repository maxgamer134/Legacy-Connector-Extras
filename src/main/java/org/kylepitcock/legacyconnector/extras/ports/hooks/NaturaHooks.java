/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/NaturaHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import java.util.Collections;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.phys.Vec3;
import org.kylepitcock.legacyconnector.api.LegacyEntities;
import org.kylepitcock.legacyconnector.api.LegacyWorlds;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/**
 * MOD-SPECIFIC: runtime side of the Natura fixes ({@code loader/.../compat/ports/NaturaFixes}). Legacy objects are {@code Object}s, reached
 * through the public addon API ({@link Mc}).
 */
public final class NaturaHooks {
    private NaturaHooks() {}

    private static final Mc MC = Mc.V1_7_10;

    /** The 1.7.10 classes these hooks test against (looked up once, when a hook first needs them). */
    private static final class Legacy {
        static final Class<?> BLOCK = MC.cls("net.minecraft.block.Block");
        static final Class<?> LEAVES = MC.cls("net.minecraft.block.BlockLeaves");
        static final Class<?> LIVING = MC.cls("net.minecraft.entity.EntityLivingBase");
        static final Object LEAVES_MATERIAL = MC.stat("net.minecraft.block.material.Material", "leaves");
    }

    /** {@code Blocks.<name>}. */
    private static Object block(String name) {
        return MC.stat("net.minecraft.init.Blocks", name);
    }

    private static Object getBlock(Object world, int x, int y, int z) {
        return Mc.call(world, "getBlock", x, y, z);
    }

    private static int getMeta(Object world, int x, int y, int z) {
        return Mc.callInt(world, "getBlockMetadata", x, y, z);
    }

    /** HeatscarSpider.setDead: skip the babies on the client and when the spider is only removed (despawn, unload), not killed. */
    public static boolean skipDeathSpawn(Object world, Object spider) {
        if (world == null || Mc.isRemote(world)) return true;
        return Legacy.LIVING.isInstance(spider) && Mc.callFloat(spider, "getHealth") > 0.0F;
    }

    /** NaturaKama.getStrVsBlock: any leaves block, not only {@code Blocks.leaves}. */
    public static boolean isLeaves(Object block) {
        return Legacy.LEAVES.isInstance(block) || Legacy.BLOCK.isInstance(block) && Mc.call(block, "getMaterial") == Legacy.LEAVES_MATERIAL;
    }

    // ------------------------------------------------------------------ workbench

    /** Where a server-side workbench screen was opened: the world, the position and the block that stood there. */
    private record Bench(Object world, int x, int y, int z, Object block) {}

    private static final Map<Object, Bench> BENCHES = Collections.synchronizedMap(new WeakHashMap<>());

    /** NGuiHandler.getServerGuiElement: remembers where the WorkbenchContainer it built belongs (1.7.10 gave it only the world). */
    public static Object workbenchAt(Object container, int x, int y, int z, Object world) {
        if (container != null && world != null) BENCHES.put(container, new Bench(world, x, y, z, getBlock(world, x, y, z)));
        return container;
    }

    /**
     * WorkbenchContainer.canInteractWith (1.7.10: always true): vanilla's ContainerWorkbench rule, the workbench still there and the player
     * within 8 blocks of its centre. A screen with no known position (the client's copy) stays open; the server's closes it.
     */
    public static boolean workbenchUsable(Object container, Object player) {
        Bench b = BENCHES.get(container);
        if (b == null || player == null) return true;
        if (getBlock(b.world, b.x, b.y, b.z) != b.block) return false;
        return Mc.callDouble(player, "getDistanceSq", b.x + 0.5D, b.y + 0.5D, b.z + 0.5D) <= 64.0D;
    }

    // ------------------------------------------------------------------ animals

    /**
     * Natura.spawnEvent: the tempt task of cows and sheep. 1.7.10 passed the whole {@code barleyFood} item (barley, flour, cotton,
     * sulfur, string...); the animals are fed barley only (the interact handler takes meta 0), so only barley tempts them. An
     * EntityAITempt for that one subtype: the legacy task runs a modern tempt goal ({@link LegacyEntities#aiTask}, mutex 3 as EntityAITempt).
     */
    public static Object barleyTempt(Object creature, double speed, Object item, boolean scaredByPlayerMovement) {
        return LegacyEntities.aiTask(creature, 3, m -> new TemptGoal(m, speed, s -> {
            if (item == null) return false;
            Object stack = MC.stack(s);
            return stack != null && Mc.item(stack) == item && Mc.damage(stack) == 0;
        }, scaredByPlayerMovement));
    }

    // ------------------------------------------------------------------ saplings and trees

    /** NSaplingBlock.updateTick: the grove's own clearing is skipped (it ran before the tree grew, so the tree found no sapling). */
    public static boolean keepGroveSapling(Object world, int x, int y, int z, Object block, int meta, int flags) {
        return false;
    }

    /**
     * NSaplingBlock.growTree. A redwood (meta 0) grows only when 40 redwood saplings stand in the 7x7 around it; then every redwood
     * sapling in the 9x9 is used up (the grown one is replaced by the tree, or put back marked if it cannot grow), as the 1.7.10 grove
     * code meant. 1.7.10 grew a redwood from any single sapling (BlockSapling's tick and bone meal), and a full grove lost its saplings
     * before the marked one could grow. Every other kind grows as before.
     */
    public static void growSapling(Object sapling, Object world, int x, int y, int z, Random random) {
        if (world != null && getBlock(world, x, y, z) == sapling && getMeta(world, x, y, z) % 8 == 0) {
            int grove = 0;
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) if (redwoodSapling(world, sapling, x + dx, y, z + dz)) grove++;
            }
            if (grove < 40) return;
            Object air = block("air");
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if ((dx != 0 || dz != 0) && redwoodSapling(world, sapling, x + dx, y, z + dz)) Mc.call(world, "setBlock", x + dx, y, z + dz, air, 0, 4);
                }
            }
        }
        Original.call(sapling, "growTree", world, x, y, z, random);
    }

    private static boolean redwoodSapling(Object world, Object sapling, int x, int y, int z) {
        return getBlock(world, x, y, z) == sapling && getMeta(world, x, y, z) % 8 == 0;
    }

    /** Netherrack, soul sand or Natura's tainted soil. */
    private static boolean isNetherSoil(Object block) {
        return block != null && (block == block("netherrack") || block == block("soul_sand") || isTaintedSoil(block));
    }

    private static boolean isTaintedSoil(Object block) {
        return block.getClass().getName().equals("mods.natura.blocks.nether.TaintedSoil");
    }

    /** WhiteTreeGen.validTreeLocation: ghostwood stands on Nether soil (1.7.10 asked for a vanilla sapling's soil: grass or dirt). */
    public static boolean netherSoil(Object soil, Object world, int x, int y, int z, Object direction, Object plant) {
        return isNetherSoil(soil);
    }

    /**
     * WhiteTreeGen.findGround (worldgen only; saplings grow where they stand): the first Nether soil with air above it, from the spawn
     * height down. 1.7.10 used the sakura search (grass or dirt from sea level + 64 down), which never finds ground in the Nether. With no
     * ground the start height comes back, where validTreeLocation turns the tree down.
     */
    public static int ghostwoodGround(Object gen, Object world, int x, int y, int z) {
        int bottom = LegacyWorlds.bottomY(world);
        for (int h = y; h > bottom; h--) {
            if (isNetherSoil(getBlock(world, x, h - 1, z)) && Mc.callBool(world, "isAirBlock", x, h, z)) return h;
        }
        return y;
    }

    /**
     * DarkwoodGen / FusewoodGen.generate, the soil check. The sapling is gone when the tree generates, so the soil was asked to sustain a
     * plains plant and only netherrack (named outright) passed: a sapling planted on soul sand or tainted soil, which the sapling allows,
     * never grew. A sapling's tree now grows on those too; worldgen keeps the 1.7.10 rule.
     */
    public static boolean saplingSoil(Object soil, Object world, int x, int y, int z, Object direction, Object plant, Object gen) {
        if (soil == null) return false;
        if (Mc.callBool(soil, "canSustainPlant", world, x, y, z, direction, plant)) return true;
        boolean worldgen = Boolean.TRUE.equals(Reflect.get(gen, "seekGround"));
        return !worldgen && (soil == block("soul_sand") || isTaintedSoil(soil));
    }

    /**
     * SaguaroBlock.canBlockStay. A fruit (meta 3-6, on the side of a trunk) stays while its trunk (meta 0) does; 1.7.10 only looked under
     * it, so a fruit over air fell off at the next neighbour update. Everything else: saguaro, sand or nothing underneath, as before.
     */
    public static boolean saguaroStays(Object saguaro, Object world, int x, int y, int z) {
        int meta = getMeta(world, x, y, z);
        if (getBlock(world, x, y, z) == saguaro && meta >= 3 && meta <= 6) {
            // the fruit grows from a trunk at x-1 (meta 5), z-1 (6), x+1 (3) or z+1 (4)
            int tx = x + (meta == 3 ? 1 : meta == 5 ? -1 : 0);
            int tz = z + (meta == 4 ? 1 : meta == 6 ? -1 : 0);
            return getBlock(world, tx, y, tz) == saguaro && getMeta(world, tx, y, tz) == 0;
        }
        Object below = getBlock(world, x, y - 1, z);
        return below == saguaro || below == block("sand") || below == null;
    }

    // ------------------------------------------------------------------ blaze rails

    /**
     * BlazeRailPowered.onMinecartPass. The powered rail, powered, pushes a cart 0.2 away from a solid block at the rail's end and speeds it
     * up (x1.2 below 0.2, else x1.05); unpowered it halves the speed. 1.7.10 pushed along the other axis (a sideways push the rail
     * cancelled). The activator rail activates the cart (a hopper cart locks, a TNT cart primes) as vanilla's does; 1.7.10's cart only
     * activated on {@code Blocks.activator_rail}.
     */
    public static void blazeRailPass(Object rail, Object world, Object cart, int x, int y, int z) {
        int meta = getMeta(world, x, y, z);
        boolean powered = meta >= 8;
        if (Boolean.TRUE.equals(Reflect.get(rail, "activator"))) {
            Mc.call(cart, "onActivatorRailPass", x, y, z, powered);
            return;
        }
        // the cart's motionX/Z are its modern entity's movement
        net.minecraft.world.entity.Entity modern = Mc.entity(cart);
        if (modern == null) return;
        Vec3 motion = modern.getDeltaMovement();
        double mx = motion.x;
        double mz = motion.z;
        if (powered) {
            if (meta == 8) { // north-south
                if (normalCube(world, x, y, z - 1)) mz += 0.2F;
                if (normalCube(world, x, y, z + 1)) mz -= 0.2F;
            } else if (meta == 9) { // east-west
                if (normalCube(world, x - 1, y, z)) mx += 0.2F;
                if (normalCube(world, x + 1, y, z)) mx -= 0.2F;
            }
            mx *= Math.abs(mx) < 0.2D ? 1.2D : 1.05D;
            mz *= Math.abs(mz) < 0.2D ? 1.2D : 1.05D;
        } else {
            mx *= 0.5D;
            mz *= 0.5D;
        }
        modern.setDeltaMovement(mx, modern.getDeltaMovement().y, mz);
        modern.hurtMarked = true; // sent to the clients, as a legacy motion write is
    }

    private static boolean normalCube(Object world, int x, int y, int z) {
        return Mc.callBool(getBlock(world, x, y, z), "isNormalCube");
    }
}
