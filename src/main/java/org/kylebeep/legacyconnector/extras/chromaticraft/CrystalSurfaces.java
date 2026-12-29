package org.kylebeep.legacyconnector.extras.chromaticraft;

import it.unimi.dsi.fastutil.longs.Long2ByteMap;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.kylebeep.legacyconnector.api.LegacyBlocks;
import org.kylebeep.legacyconnector.api.LegacyVersion;

/** The surfaces players placed cave crystals on: saved with the world, and told to the players who see the chunk. */
final class CrystalSurfaces extends SavedData {
    private static final String NAME = "legacyconnector_extras_cave_crystals";
    /** The client's: read by the threads that build chunks. */
    private static final Map<Long, Direction> SHOWN = new ConcurrentHashMap<>();
    /** Where each player clicked last; the placing that follows happens in the same tick. */
    private static final Map<Player, Click> CLICKS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private record Click(BlockPos placed, Direction surface, long time) {}

    private final Long2ObjectOpenHashMap<Long2ByteOpenHashMap> chunks = new Long2ObjectOpenHashMap<>();

    static void listen(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, (PlayerInteractEvent.RightClickBlock e) -> {
            if (e.getLevel() instanceof ServerLevel level && e.getFace() != null) {
                CLICKS.put(e.getEntity(), new Click(e.getPos().relative(e.getFace()), e.getFace().getOpposite(), level.getGameTime()));
            }
        });
        bus.addListener(EventPriority.LOWEST, (BlockEvent.EntityPlaceEvent e) -> {
            if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof Player player) || !crystal(e.getPlacedBlock())) return;
            Click click = CLICKS.get(player);
            // a crystal that takes the place of grass stands on no side that was clicked
            boolean known = click != null && click.time == level.getGameTime() && click.placed.equals(e.getPos());
            of(level).set(level, e.getPos(), known ? click.surface : null);
        });
        bus.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent e) -> {
            if (e.getLevel() instanceof ServerLevel level && crystal(e.getState())) of(level).set(level, e.getPos(), null);
        });
        bus.addListener((ChunkWatchEvent.Sent e) -> of(e.getLevel()).send(e.getLevel(), e.getPos(), e.getPlayer()));
        bus.addListener((LevelEvent.Unload e) -> {
            if (e.getLevel().isClientSide()) SHOWN.clear();
        });
    }

    private static boolean crystal(BlockState state) {
        return LegacyBlocks.versionOf(state).filter(v -> v == LegacyVersion.V1_7_10).isPresent()
                && LegacyBlocks.legacyBlock(state, LegacyVersion.V1_7_10).filter(b -> b.getClass().getName().equals(CaveCrystals.BLOCK)).isPresent();
    }

    private static CrystalSurfaces of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(CrystalSurfaces::new, CrystalSurfaces::read, null), NAME);
    }

    /** @param surface null to forget the place */
    private void set(ServerLevel level, BlockPos pos, Direction surface) {
        long chunk = ChunkPos.asLong(pos);
        Long2ByteOpenHashMap in = chunks.get(chunk);
        if (surface == null) {
            if (in == null || !in.containsKey(pos.asLong())) return;
            in.remove(pos.asLong());
            if (in.isEmpty()) chunks.remove(chunk);
        } else {
            if (in == null) chunks.put(chunk, in = new Long2ByteOpenHashMap());
            in.put(pos.asLong(), (byte) surface.get3DDataValue());
        }
        setDirty();
        CrystalSurfacePayload told = new CrystalSurfacePayload(new long[] {pos.asLong()},
                new byte[] {surface == null ? CrystalSurfacePayload.NONE : (byte) surface.get3DDataValue()});
        for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(new ChunkPos(pos), false)) told.to(player);
    }

    private void send(ServerLevel level, ChunkPos chunk, ServerPlayer player) {
        Long2ByteOpenHashMap in = chunks.get(chunk.toLong());
        if (in == null) return;
        // an explosion or a machine took the crystal away
        if (in.keySet().removeIf((long p) -> !crystal(level.getBlockState(BlockPos.of(p))))) setDirty();
        if (in.isEmpty()) {
            chunks.remove(chunk.toLong());
            return;
        }
        long[] places = new long[in.size()];
        byte[] surfaces = new byte[places.length];
        int i = 0;
        for (Long2ByteMap.Entry e : in.long2ByteEntrySet()) {
            places[i] = e.getLongKey();
            surfaces[i++] = e.getByteValue();
        }
        new CrystalSurfacePayload(places, surfaces).to(player);
    }

    /** On the client: the surface a player chose for the crystal at a place, or null. */
    static Direction shown(long place) {
        return SHOWN.get(place);
    }

    static void show(long place, byte surface) {
        if (surface == CrystalSurfacePayload.NONE) SHOWN.remove(place);
        else SHOWN.put(place, Direction.from3DDataValue(surface));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        int size = chunks.values().stream().mapToInt(Long2ByteOpenHashMap::size).sum(), i = 0;
        long[] places = new long[size];
        byte[] surfaces = new byte[size];
        for (Long2ByteOpenHashMap in : chunks.values()) {
            for (Long2ByteMap.Entry e : in.long2ByteEntrySet()) {
                places[i] = e.getLongKey();
                surfaces[i++] = e.getByteValue();
            }
        }
        tag.putLongArray("places", places);
        tag.putByteArray("surfaces", surfaces);
        return tag;
    }

    static CrystalSurfaces read(CompoundTag tag, HolderLookup.Provider registries) {
        CrystalSurfaces data = new CrystalSurfaces();
        long[] places = tag.getLongArray("places");
        byte[] surfaces = tag.getByteArray("surfaces");
        for (int i = 0; i < Math.min(places.length, surfaces.length); i++) {
            data.chunks.computeIfAbsent(ChunkPos.asLong(BlockPos.of(places[i])), k -> new Long2ByteOpenHashMap()).put(places[i], surfaces[i]);
        }
        return data;
    }
}
