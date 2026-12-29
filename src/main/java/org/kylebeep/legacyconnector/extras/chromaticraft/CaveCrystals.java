package org.kylebeep.legacyconnector.extras.chromaticraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.kylebeep.legacyconnector.api.LegacyAccess;
import org.kylebeep.legacyconnector.extras.legacy.Mc;
import org.kylebeep.legacyconnector.extras.ports.hooks.Reflect;

/**
 * MOD-SPECIFIC (ChromatiCraft, 1.7.10): cave crystals on walls and ceilings.
 *
 * <p>The block's metadata is the colour, all 16 values of it, so the surface a crystal stands on is read from what is beside it: the floor, else the
 * ceiling (the mod draws that one itself), else a wall. A crystal placed by hand on another surface than that is remembered ({@link CrystalSurfaces}).
 */
public final class CaveCrystals {
    static final String BLOCK = "Reika.ChromatiCraft.Block.Crystal.BlockCaveCrystal";
    private static final Mc MC = Mc.V1_7_10;
    private static final Direction[] SIDES = Direction.values();

    private CaveCrystals() {}

    /**
     * In the generator, in place of {@code canGenerateAt}: the mod's own answer, or the same conditions with the ground on another side.
     *
     * @param generator the generator's class
     */
    public static boolean canGenerateAt(Object world, int x, int y, int z, Class<?> generator) {
        if ((Boolean) LegacyAccess.invokeStatic(generator, "canGenerateAt", world, x, y, z)) return true;
        if (!air(world, x, y, z)) {
            if (MC.is(Mc.call(world, "getBlock", x, y, z), "net.minecraft.block.BlockLiquid")) return false;
            Class<?> helper = Reflect.modClass(generator, "Reika.DragonAPI.Libraries.World.ReikaWorldHelper");
            if (helper == null || !(Boolean) LegacyAccess.invokeStatic(helper, "softBlocks", world, x, y, z)) return false;
        }
        boolean ground = false, open = false;
        for (Direction d : SIDES) {
            int nx = x + d.getStepX(), ny = y + d.getStepY(), nz = z + d.getStepZ();
            if (air(world, nx, ny, nz)) open = true;
            else if (!ground) ground = (Boolean) LegacyAccess.invokeStatic(generator, "canGenerateOn", world, nx, ny, nz);
        }
        return ground && open;
    }

    private static boolean air(Object world, int x, int y, int z) {
        return (Boolean) Mc.call(world, "isAirBlock", x, y, z);
    }

    /**
     * In the renderer, where the mod has decided whether a crystal hangs from the ceiling: decides for a cave crystal which surface it stands on.
     *
     * @return whether it hangs; for a wall the points are turned ({@link CrystalTurn}) until the method ends
     */
    public static boolean hangs(boolean hangs, Object world, int x, int y, int z, Object block) {
        CrystalTurn.done();
        if (!block.getClass().getName().equals(BLOCK)) return hangs;
        Direction surface = CrystalSurfaces.shown(BlockPos.asLong(x, y, z));
        if (surface == null) {
            if (hangs) return true;
            surface = SIDES[CrystalTurn.surface(side -> {
                Direction d = SIDES[side];
                return solid(world, x + d.getStepX(), y + d.getStepY(), z + d.getStepZ(), d.getOpposite());
            })];
        }
        CrystalTurn.to(surface.get3DDataValue());
        return surface == Direction.UP;
    }

    private static boolean solid(Object world, int x, int y, int z, Direction face) {
        return (Boolean) Mc.call(Mc.call(world, "getBlock", x, y, z), "isSideSolid", world, x, y, z,
                MC.callStatic("net.minecraftforge.common.util.ForgeDirection", "getOrientation", face.get3DDataValue()));
    }
}
