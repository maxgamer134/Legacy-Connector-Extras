package org.kylebeep.legacyconnector.extras.witchery;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.kylebeep.legacyconnector.api.LegacyWorlds;
import org.kylebeep.legacyconnector.extras.legacy.Mc;

/**
 * MOD-SPECIFIC (Witchery 1.7.10, town walls): the top of a village's wall climbs hills in longer level pieces. Legacy Connector itself lets the wall
 * follow the land with the mod's nine blocks everywhere; here the top is planned for the whole ring before the first block is placed and takes the
 * straightest way over the land that leaves it six to twelve blocks high. Beside a cliff it climbs a block a column, the mod's own steepest, and is
 * higher; at the gates it is never under the mod's nine. On flat ground it has the nine blocks of the mod. The mouth of a cave is crossed at the
 * height of its rims, as Legacy Connector does.
 */
public final class GentleTownWall {
    private static final int UNKNOWN = TownWallPlan.UNKNOWN;
    private static final String MATERIAL = "net.minecraft.block.material.Material";

    private GentleTownWall() {}

    /**
     * The top of a column of {@code placeWalls}, asked once its foot ({@code base}) is known and before any of its blocks is placed. {@code top} is
     * the one it would have without this, and stays where nothing is known of the ground.
     */
    public static int top(Object world, byte[][] grid, int i, int j, int minX, int minZ, int base, int top) {
        if (!TownWallPlan.knows(grid)) TownWallPlan.plan(grid, new InWorld(world, minX, minZ));
        return TownWallPlan.top(grid, i, j, base, top);
    }

    /** The ground read as the mod reads it, through its own world. Only chunks that are there: Legacy Connector loaded the ring's just before. */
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
