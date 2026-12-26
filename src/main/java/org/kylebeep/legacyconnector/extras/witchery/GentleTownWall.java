package org.kylebeep.legacyconnector.extras.witchery;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.kylebeep.legacyconnector.api.LegacyWorlds;
import org.kylebeep.legacyconnector.extras.legacy.Mc;

/**
 * MOD-SPECIFIC (Witchery 1.7.10, town walls): a village's wall goes over hills, and its top climbs them in longer level pieces. The mod begins every
 * column at the height of the one post in the village's middle and goes down to the ground: ground above the post gets no wall, and going up a slope
 * steeper than one block a step the wall ends below the grass. Its villages stood on flat land, a modern one also stands on hills. Here a column
 * begins above its own ground, and the top is planned for the whole ring before the first block is placed and takes the
 * straightest way over the land that leaves it six to twelve blocks high. Beside a cliff it climbs a block a column, the mod's own steepest, and is
 * higher; at the gates it is never under the mod's nine. On flat ground it has the nine blocks of the mod. The mouth of a cave is crossed like
 * water, at the height of its rims: 1.7.10's land had no openings as wide as a village's wall, and the wall went down to the cave's floor. The blocks,
 * the gates, the guards and what the wall may replace stay the mod's own code.
 */
public final class GentleTownWall {
    private static final int UNKNOWN = TownWallPlan.UNKNOWN;
    private static final String MATERIAL = "net.minecraft.block.material.Material";

    private GentleTownWall() {}

    /** The height a column's search for the ground begins at (the mod: {@code postY}). Asked before the column is built; the ring's first plans it. */
    public static int start(Object world, byte[][] grid, int i, int j, int minX, int minZ, int postY) {
        if (!TownWallPlan.knows(grid)) plan(world, grid, minX, minZ);
        return TownWallPlan.start(grid, i, j, postY);
    }

    /** The height a column's search for the ground ends at although it found none (the mod: 1). */
    public static int floor(byte[][] grid, int i, int j) {
        return TownWallPlan.floor(grid, i, j);
    }

    private static void plan(Object world, byte[][] grid, int minX, int minZ) {
        load(world, grid, minX, minZ);
        TownWallPlan.plan(grid, new InWorld(world, minX, minZ));
    }

    /** Loads the chunks the ring runs through, once for a village: 1.7.10 loaded them as the wall read them, however far they were from a player. */
    private static void load(Object world, byte[][] grid, int minX, int minZ) {
        if (!(LegacyWorlds.fromLegacy(world) instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        Set<Long> loaded = new HashSet<>();
        for (int i = 0; i < grid.length; i++) {
            for (int j = 0; j < grid[i].length; j++) {
                if (!TownWallPlan.wall(grid, i, j)) continue;
                for (int dx = -1; dx <= 1; dx += 2) {
                    for (int dz = -1; dz <= 1; dz += 2) {
                        int cx = minX + i + dx >> 4, cz = minZ + j + dz >> 4;
                        if (loaded.add(ChunkPos.asLong(cx, cz))) level.getChunk(cx, cz);
                    }
                }
            }
        }
    }

    /**
     * The top of a column of {@code placeWalls}, asked once its foot ({@code base}) is known and before any of its blocks is placed. {@code top} is
     * the one it would have without this, and stays where nothing is known of the ground.
     */
    public static int top(Object world, byte[][] grid, int i, int j, int minX, int minZ, int base, int top) {
        if (!TownWallPlan.knows(grid)) plan(world, grid, minX, minZ);
        return TownWallPlan.top(grid, i, j, base, top);
    }

    /** The ground read as the mod reads it, through its own world. Only chunks that are there: {@link #load} asked for the ring's just before. */
    private static final class InWorld implements TownWallPlan.Ground {
        private final Object world;
        private final int minX, minZ;
        private final Object leaves = Mc.V1_7_10.stat(MATERIAL, "leaves"), wood = Mc.V1_7_10.stat(MATERIAL, "wood"),
                plants = Mc.V1_7_10.stat(MATERIAL, "plants");
        private final Map<Object, Boolean> solid = new IdentityHashMap<>();

        InWorld(Object world, int minX, int minZ) {
            this.world = world;
            this.minX = minX;
            this.minZ = minZ;
        }

        @Override
        public int from(int a, int b) {
            int x = minX + a, z = minZ + b, y = UNKNOWN;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (!Mc.callBool(world, "blockExists", x + dx, 64, z + dz)) return UNKNOWN;
                    y = Math.max(y, Mc.callInt(world, "getHeightValue", x + dx, z + dz));
                }
            }
            return y;
        }

        @Override
        public boolean solid(int a, int b, int y) {
            return solid.computeIfAbsent(Mc.call(world, "getBlock", minX + a, y, minZ + b), block -> {
                Object m = Mc.call(block, "getMaterial");
                return Mc.callBool(block, "isNormalCube") && !Mc.callBool(m, "isReplaceable") && m != leaves && m != wood && m != plants;
            });
        }

        @Override
        public int land(int a, int b) {
            return GentleTownWall.land(world, minX + a, minZ + b);
        }
    }

    /** What the game's surface rules take for the surface: the noise of the land before caves are cut into it (NoiseChunk.preliminarySurfaceLevel). */
    static int land(Object world, int x, int z) {
        if (!(LegacyWorlds.fromLegacy(world) instanceof ServerLevel level)
                || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)) return UNKNOWN;
        var noise = generator.generatorSettings().value().noiseSettings();
        var density = level.getChunkSource().randomState().router().initialDensityWithoutJaggedness();
        for (int y = noise.minY() + noise.height(); y >= noise.minY(); y -= noise.getCellHeight()) {
            if (density.compute(new DensityFunction.SinglePointContext(x & ~3, y, z & ~3)) > 0.390625D) return y;
        }
        return UNKNOWN;
    }
}
