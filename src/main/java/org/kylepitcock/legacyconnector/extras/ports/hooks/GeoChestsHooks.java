/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): compat/mods/ports/GeoChestsHooks.
 */
package org.kylepitcock.legacyconnector.extras.ports.hooks;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.kylepitcock.legacyconnector.extras.legacy.Mc;

/** MOD-SPECIFIC: runtime side of the GeoChests fixes ({@code loader/.../compat/ports/GeoChestsFixes}). */
public final class GeoChestsHooks {
    private static final Mc MC = Mc.V1_7_10;
    /** NBT type id of a compound (1.7.10 {@code Constants.NBT.TAG_COMPOUND}). */
    private static final int TAG_COMPOUND = 10;

    private GeoChestsHooks() {}

    /**
     * The lowest y offset of a geochest's swap cube, for its exclude ranges: {@code 1 - size} with Swap Down, else 0 (1.7.10 left the
     * downward shift out of the ranges, so a nested chest's cube could be swapped twice).
     */
    public static int cubeKMin(Object chest) {
        try {
            boolean down = Boolean.TRUE.equals(Reflect.get(chest, "m_digDown"));
            int size = (Integer) Reflect.get(chest, "m_size");
            return down ? 1 - size : 0;
        } catch (RuntimeException e) {
            return (Integer) Reflect.get(chest, "m_kMin");
        }
    }

    /**
     * A stored entity coming back next to its live copy gets a fresh UUID (the modern level refuses a second entity with the same UUID,
     * so it was lost; 1.7.10 allowed duplicates).
     */
    public static void freshUuid(Object world, Object entity) {
        Entity modern = Mc.entity(entity);
        if (world == null || modern == null) return;
        ServerLevel level = MC.serverLevel(world);
        if (level == null) return;
        if (level.getEntity(modern.getUUID()) != null) modern.setUUID(java.util.UUID.randomUUID());
    }

    // ------------------------------------------------------------------ two-block blocks on the cube edge

    /**
     * calculateBlocksToSwap: the block id a cell is stored with. A two-block block (door, tall plant, bed) whose other half is outside the
     * cube, or in an excluded range, is stored as air (0): its inner half is cleared with the cube and the outer half pops off, so nothing
     * is doubled. 1.7.10 did this only for the upper half of a tall plant on the bottom layer.
     */
    public static int twoBlockId(Object chest, int id, int x, int y, int z, ArrayList<?> exclude) {
        if (id <= 0 || !MC.is(chest, "net.minecraft.tileentity.TileEntity")) return id;
        Object world = Mc.get(chest, "worldObj"); // a real field of the legacy TileEntity
        if (world == null) return id;
        try {
            int[] partner = partnerOf(world, x, y, z);
            if (partner == null) return id;
            if (inCube(chest, partner[0], partner[1], partner[2]) && !excluded(exclude, partner[0], partner[1], partner[2])) return id;
            return 0;
        } catch (RuntimeException e) {
            return id;
        }
    }

    /** The metadata stored with {@link #twoBlockId}: 0 for a cell stored as air. */
    public static int twoBlockMeta(int meta, int id) {
        return id == 0 ? 0 : meta;
    }

    /**
     * The other half of a two-block block at x, y, z, or null: the modern state's half or bed part (of the live level the world stands for),
     * else the legacy door/plant/bed metadata.
     */
    private static int[] partnerOf(Object world, int x, int y, int z) {
        net.minecraft.world.level.Level level = MC.liveLevel(world);
        if (level != null) {
            BlockState s = level.getBlockState(new BlockPos(x, y, z));
            if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                return new int[] {x, s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? y + 1 : y - 1, z};
            }
            if (s.getBlock() instanceof BedBlock && s.hasProperty(BedBlock.PART) && s.hasProperty(BedBlock.FACING)) {
                Direction f = s.getValue(BedBlock.FACING);
                if (s.getValue(BedBlock.PART) == BedPart.HEAD) f = f.getOpposite();
                return new int[] {x + f.getStepX(), y, z + f.getStepZ()};
            }
        }
        Object block = Mc.call(world, "getBlock", x, y, z);
        int meta = Mc.callInt(world, "getBlockMetadata", x, y, z);
        if (MC.is(block, "net.minecraft.block.BlockDoor") || MC.is(block, "net.minecraft.block.BlockDoublePlant")) return new int[] {x, (meta & 8) != 0 ? y - 1 : y + 1, z};
        if (MC.is(block, BED)) {
            int[] toHead = ((int[][]) MC.stat(BED, "bedDirections"))[meta & 3];
            int sign = Boolean.TRUE.equals(MC.callStatic(BED, "isBlockHeadOfBed", meta)) ? -1 : 1;
            return new int[] {x + sign * toHead[0], y, z + sign * toHead[1]};
        }
        return null;
    }

    private static final String BED = "net.minecraft.block.BlockBed";

    /** Whether x, y, z is in the chest's swap cube (the cells calculateBlocksToSwap walks). */
    private static boolean inCube(Object chest, int x, int y, int z) {
        int size = (Integer) Reflect.get(chest, "m_size");
        int x0 = Mc.getInt(chest, "xCoord") + (Integer) Reflect.get(chest, "m_iMin");
        int z0 = Mc.getInt(chest, "zCoord") + (Integer) Reflect.get(chest, "m_jMin");
        int y0 = Mc.getInt(chest, "yCoord") + (Integer) Reflect.get(chest, "m_kMin") + (Boolean.TRUE.equals(Reflect.get(chest, "m_digDown")) ? 1 - size : 0);
        return x >= x0 && x < x0 + size && y >= y0 && y < y0 + size && z >= z0 && z < z0 + size;
    }

    /** Whether x, y, z is in one of the swap's exclude ranges (GeoChestTileEntity.Range3D, bounds inclusive). */
    private static boolean excluded(ArrayList<?> exclude, int x, int y, int z) {
        if (exclude == null) return false;
        for (Object r : exclude) {
            if (r == null) continue;
            if (x >= (Integer) Reflect.get(r, "m_xMin") && x <= (Integer) Reflect.get(r, "m_xMax") && y >= (Integer) Reflect.get(r, "m_yMin")
                    && y <= (Integer) Reflect.get(r, "m_yMax") && z >= (Integer) Reflect.get(r, "m_zMin") && z <= (Integer) Reflect.get(r, "m_zMax")) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ hanging entities

    /**
     * swapEntitiesOut: {@code entityList.add(e)}, except for a painting or item frame that cannot hang where it came out (its wall is not
     * there): that one drops as an item, as a broken painting does. 1.7.10 added it floating until its next survival check.
     */
    @SuppressWarnings("unchecked")
    public static boolean addOrDropHanging(List<?> list, Object e) {
        if (MC.is(e, "net.minecraft.entity.EntityHanging")) {
            Object world = MC.worldOf(e);
            if (world != null && !Mc.isRemote(world) && !Mc.callBool(e, "onValidSurface")) {
                Mc.call(e, "onBroken", (Object) null);
                Mc.call(e, "setDead");
                return false;
            }
        }
        return ((List<Object>) list).add(e);
    }

    // ------------------------------------------------------------------ client sync

    /**
     * getDescriptionPacket: the client copy keeps the stored blocks, items and options (the GUI shows them) and leaves out the stored block
     * entities ({@code B} of every cell) and mobs ({@code e}, {@code k}), which only the server uses.
     */
    public static void clientTag(Object tag) {
        if (tag == null) return;
        // the legacy tag's own methods: the lists and compounds they return are views of the same tag
        Mc.call(tag, "removeTag", "e");
        Mc.call(tag, "removeTag", "k");
        Object layers = Mc.call(tag, "getTagList", "i", TAG_COMPOUND);
        for (int l = 0, n = Mc.callInt(layers, "tagCount"); l < n; l++) {
            Object cells = Mc.call(Mc.call(layers, "getCompoundTagAt", l), "getTagList", "j", TAG_COMPOUND);
            for (int c = 0, m = Mc.callInt(cells, "tagCount"); c < m; c++) Mc.call(Mc.call(cells, "getCompoundTagAt", c), "removeTag", "B");
        }
    }

    // ------------------------------------------------------------------ creative break

    private static volatile java.lang.reflect.Method dropMethod;

    /**
     * GeoChest.removedByPlayer: {@code dropChestAsItemWithNBT(world, x, y, z)}, skipped for a creative player breaking a chest that holds
     * nothing (no stored block, mob or name). 1.7.10 dropped every geochest broken in creative.
     */
    public static void dropChest(Object block, Object world, int x, int y, int z, Object player) {
        if (player != null && Mc.creative(player) && isEmpty(Mc.call(world, "getTileEntity", x, y, z))) return;
        try {
            java.lang.reflect.Method m = dropMethod;
            if (m == null || !m.getDeclaringClass().isInstance(block)) {
                m = findDrop(block.getClass());
                dropMethod = m;
            }
            m.invoke(block, world, x, y, z);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error r) throw r;
            throw new IllegalStateException(e.getCause());
        }
    }

    private static java.lang.reflect.Method findDrop(Class<?> cls) {
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Method m = c.getDeclaredMethod("dropChestAsItemWithNBT", MC.cls("net.minecraft.world.World"), int.class, int.class, int.class);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException e) {
                // look in the superclass
            }
        }
        throw new IllegalStateException("no dropChestAsItemWithNBT in " + cls.getName());
    }

    /** Whether a geochest tile holds nothing: no stored block in any layer, no stored mob and no name. */
    private static boolean isEmpty(Object chest) {
        if (chest == null) return false;
        try {
            Object name = Reflect.get(chest, "m_name");
            if (name instanceof String s && !s.isEmpty()) return false;
            int size = (Integer) Reflect.get(chest, "m_size");
            List<?> layers = (List<?>) Reflect.get(chest, "m_inventories");
            for (int k = 0; k < layers.size(); k++) {
                Object layer = layers.get(k);
                if (k == 0 && Reflect.get(layer, "entitiesNBT") instanceof List<?> mobs && !mobs.isEmpty()) return false;
                for (int slot = 0; slot < size * size; slot++) {
                    if ((Integer) Reflect.call(layer, "getBlockIDInSlot", int.class, slot) != 0) return false;
                }
            }
            return true;
        } catch (RuntimeException e) {
            return false; // unknown shape: drop, as 1.7.10 did
        }
    }

    // ------------------------------------------------------------------ geobed respawn

    /**
     * GeobedBlock.onSuccessfulSleep: the player's forced respawn point becomes the free spot beside the geobed (above it when there is
     * none), the native way. A later normal bed replaces it as usual; 1.7.10 kept its own point and teleported there on every respawn.
     */
    public static void geobedSpawn(Object player, int x, int y, int z) {
        if (player == null) return;
        Object world = MC.worldOf(player);
        if (world == null || Mc.isRemote(world)) return;
        Object spot = MC.callStatic(BED, "getSafeExitLocation", world, x, y, z, 0);
        Mc.call(player, "setSpawnChunk", spot != null ? spot : MC.make("net.minecraft.util.ChunkCoordinates", x, y + 1, z), true);
    }

    /**
     * RespawnEventListener: whether the geobed teleport runs. Only for a player whose last bed was a geobed and who has no respawn point
     * (data saved before the geobed set one); with a point the game's own respawn already put the player there or at a later bed.
     */
    public static boolean geobedTeleport(boolean lastBedGeo, Object player) {
        if (!lastBedGeo) return false;
        if (Mc.entity(player) instanceof net.minecraft.server.level.ServerPlayer sp) return sp.getRespawnPosition() == null;
        return true;
    }

    // ------------------------------------------------------------------ item renderer

    /**
     * GeoChestItemRenderer.renderItem: the offset the chest model is drawn at. In the inventory and on the ground the item space is centred
     * on the origin, so the model (a 0..1 cube) is moved back by half a block; held, the space is the 0..1 cube already.
     */
    public static double itemOffset(Object type) {
        return type instanceof Enum<?> e && e.getDeclaringClass() == MC.find("net.minecraftforge.client.IItemRenderer$ItemRenderType")
                && (e.name().equals("INVENTORY") || e.name().equals("ENTITY")) ? -0.5 : 0.0;
    }
}
