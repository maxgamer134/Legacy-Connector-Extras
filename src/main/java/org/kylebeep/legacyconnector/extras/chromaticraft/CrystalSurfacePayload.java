package org.kylebeep.legacyconnector.extras.chromaticraft;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.kylebeep.legacyconnector.extras.ExtrasMod;

/** The surfaces cave crystals stand on ({@link CrystalSurfaces}), server to client. {@code surfaces} has one entry for each of {@code places}. */
public record CrystalSurfacePayload(long[] places, byte[] surfaces) implements CustomPacketPayload {
    /** Nobody chose a surface there. */
    static final byte NONE = -1;
    /** A chunk has 98304 places in the overworld. */
    private static final int MAX = 1 << 17;
    public static final Type<CrystalSurfacePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExtrasMod.ID, "crystal_surfaces"));
    public static final StreamCodec<FriendlyByteBuf, CrystalSurfacePayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeByteArray(p.surfaces);
        for (long place : p.places) buf.writeLong(place);
    }, buf -> {
        byte[] surfaces = buf.readByteArray(MAX);
        long[] places = new long[surfaces.length];
        for (int i = 0; i < places.length; i++) places[i] = buf.readLong();
        return new CrystalSurfacePayload(places, surfaces);
    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Optional: a client or server without Extras still connects; it draws the crystals on the surface it finds itself. */
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC, (payload, context) -> payload.show(context.player().level()));
    }

    void to(ServerPlayer player) {
        if (player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, this);
    }

    private void show(net.minecraft.world.level.Level level) {
        for (int i = 0; i < places.length; i++) {
            CrystalSurfaces.show(places[i], surfaces[i]);
            BlockPos pos = BlockPos.of(places[i]);
            var state = level.getBlockState(pos);
            level.sendBlockUpdated(pos, state, state, 8); // draws the section again
        }
    }
}
