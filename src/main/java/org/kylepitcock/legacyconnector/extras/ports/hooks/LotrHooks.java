/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/LotrHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import java.util.Random;
import net.minecraft.world.entity.Entity;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/** MOD-SPECIFIC: runtime side of the Lord of the Rings mod fixes ({@code loader/.../compat/ports/LotrFixes}). */
public final class LotrHooks {
    /** How far from a mob spawner a player may be to edit it (the reach of a block click, with room). */
    private static final double SPAWNER_EDIT_RANGE_SQ = 8.0D * 8.0D;

    private static final Mc MC = Mc.V1_7_10;
    private static final String BLOCKS = "net.minecraft.init.Blocks";
    private static final String GL11 = "org.lwjgl.opengl.GL11";

    private LotrHooks() {}

    private static boolean creative(Object player) {
        return Mc.creative(player);
    }

    /** LOTRPacketEditNPCRespawner: only a creative player's packet may destroy a respawner (its data edit was already creative-only). */
    public static boolean respawnerDestroy(boolean destroy, Object player) {
        return destroy && creative(player);
    }

    /** LOTRGuiNPCRespawner: a typed name that is no NPC keeps the old spawn class (1.7.10 cleared it). */
    public static void respawnerClass(Object spawner, Class<?> typed, String field) {
        if (typed != null && spawner != null) Reflect.set(spawner, field, typed);
    }

    /**
     * LOTRPacketMobSpawner: the spawner the packet edits, or null (nothing changes) unless the sender is a creative player in that world
     * within reach of it. 1.7.10 trusted any client.
     */
    public static Object spawnerToEdit(Object world, int x, int y, int z, Object context) {
        Object handler = context == null ? null : Mc.call(context, "getServerHandler");
        Object player = handler == null ? null : Mc.get(handler, "playerEntity");
        if (world == null || !creative(player) || MC.worldOf(player) != world) return null;
        if (Mc.callDouble(player, "getDistanceSq", x + 0.5D, y + 0.5D, z + 0.5D) > SPAWNER_EDIT_RANGE_SQ) return null;
        return Mc.call(world, "getTileEntity", x, y, z);
    }

    /** LOTREntityMarshWraith.attackEntityFrom: /kill (the modern genericKill) goes through; other harm still needs a bane weapon. */
    public static boolean wraithKilled(Object source) {
        // the legacy view of a modern source keeps its message id
        return source != null && "genericKill".equals(Mc.call(source, "getDamageType"));
    }

    /** LOTRBlockMudGrass.updateTick: 1.7.10 grass's tick, decaying to mud instead of vanilla dirt. */
    public static void mudGrassTick(Object grass, Object world, int x, int y, int z, Random random, Object mud) {
        grassTick(world, x, y, z, random, mud);
    }

    /** LOTRBlockMudGrass.fertilize: bone meal walks across mud grass as well as grass. */
    public static void mudGrassFertilize(Object grass, Object world, Random random, int x, int y, int z, Object mudGrass) {
        growGrass(world, random, x, y, z, mudGrass);
    }

    /**
     * 1.7.10's grass tick (BlockGrass.updateTick) at the position, turning the block there into {@code decayTo} in the dark (light above
     * under 4, through a block that blocks light); in daylight (9+) it spreads to plain dirt nearby.
     */
    private static void grassTick(Object world, int x, int y, int z, Random random, Object decayTo) {
        if (world == null || Mc.isRemote(world)) return;
        Object dirt = MC.stat(BLOCKS, "dirt");
        if (light(world, x, y + 1, z) < 4 && Mc.callInt(world, "getBlockLightOpacity", x, y + 1, z) > 2) {
            Mc.call(world, "setBlock", x, y, z, decayTo);
        } else if (light(world, x, y + 1, z) >= 9) {
            Object grass = MC.stat(BLOCKS, "grass");
            for (int l = 0; l < 4; l++) {
                int i1 = x + random.nextInt(3) - 1, j1 = y + random.nextInt(5) - 3, k1 = z + random.nextInt(3) - 1;
                Object above = block(world, i1, j1 + 1, k1);
                if (block(world, i1, j1, k1) == dirt && Mc.callInt(world, "getBlockMetadata", i1, j1, k1) == 0 && light(world, i1, j1 + 1, k1) >= 4
                        && Mc.callInt(above, "getLightOpacity", world, i1, j1 + 1, k1) <= 2) {
                    Mc.call(world, "setBlock", i1, j1, k1, grass);
                }
            }
        }
    }

    /**
     * 1.7.10's bone meal on grass (BlockGrass.func_149853_b): 128 walks across grass from the block above, each ending in a tuft of tall grass
     * (or, one in eight, the biome's flower). {@code alsoWalkable} counts as grass for the walk besides {@code Blocks.grass}.
     */
    private static void growGrass(Object world, Random random, int x, int y, int z, Object alsoWalkable) {
        if (world == null || Mc.isRemote(world)) return;
        Object grass = MC.stat(BLOCKS, "grass");
        Object tallgrass = MC.stat(BLOCKS, "tallgrass");
        Object air = MC.stat("net.minecraft.block.material.Material", "air");
        walks:
        for (int l = 0; l < 128; l++) {
            int i1 = x, j1 = y + 1, k1 = z;
            for (int l1 = 0; l1 < l / 16; l1++) {
                i1 += random.nextInt(3) - 1;
                j1 += (random.nextInt(3) - 1) * random.nextInt(3) / 2;
                k1 += random.nextInt(3) - 1;
                Object below = block(world, i1, j1 - 1, k1);
                if (below != grass && (alsoWalkable == null || below != alsoWalkable) || Mc.callBool(block(world, i1, j1, k1), "isNormalCube")) continue walks;
            }
            if (Mc.call(block(world, i1, j1, k1), "getMaterial") != air) continue;
            if (random.nextInt(8) != 0) {
                if (Mc.callBool(tallgrass, "canBlockStay", world, i1, j1, k1)) Mc.call(world, "setBlock", i1, j1, k1, tallgrass, 1, 3);
            } else {
                Object biome = Mc.call(world, "getBiomeGenForCoords", i1, k1);
                if (biome != null) Mc.call(biome, "plantFlower", world, random, i1, j1, k1);
            }
        }
    }

    private static Object block(Object world, int x, int y, int z) {
        return Mc.call(world, "getBlock", x, y, z);
    }

    private static int light(Object world, int x, int y, int z) {
        return Mc.callInt(world, "getBlockLightValue", x, y, z);
    }

    // ------------------------------------------------------------------ client

    /** LOTRRenderSaruman: the twitch alternates every 60 ticks (1.7.10 flipped it on every frame drawn in such a tick). */
    public static boolean sarumanTwitch(Object saruman) {
        Entity modern = Mc.entity(saruman); // Entity.ticksExisted is the modern entity's tickCount
        return modern != null && (modern.tickCount / 60) % 2 == 1;
    }

    /**
     * LOTRRenderBird: the stolen item hangs from the head's pivot only. The head's own rotation (20 degrees when perched) swung the offset,
     * tuned for the level head in flight, back over the bird's shoulders.
     */
    public static void birdHeadPivot(Object head, float scale) {
        if (head == null) return;
        MC.callStatic(GL11, "glTranslatef", point(head, "rotationPointX") * scale, point(head, "rotationPointY") * scale, point(head, "rotationPointZ") * scale);
    }

    private static float point(Object model, String field) {
        return ((Number) Mc.get(model, field)).floatValue();
    }

    /** LOTRRenderBlocks.renderInvCommandTable: the two-block-wide table is drawn at half size as an item. */
    public static void commandTableItemStart() {
        MC.callStatic(GL11, "glPushMatrix");
        MC.callStatic(GL11, "glScalef", 0.5F, 0.5F, 0.5F);
    }

    public static void commandTableItemEnd() {
        MC.callStatic(GL11, "glPopMatrix");
    }
}
