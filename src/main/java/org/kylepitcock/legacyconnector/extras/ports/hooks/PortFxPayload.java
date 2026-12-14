package org.kylepitcock.legacyconnector.extras.ports.hooks;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.kylepitcock.legacyconnector.extras.ExtrasMod;

/** One batch of {@link PortFx} effects of one key, server to client. */
public record PortFxPayload(String key, byte[] data) implements CustomPacketPayload {
    public static final Type<PortFxPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExtrasMod.ID, "port_fx"));
    /** A key names a registered handler; data is bounded by PortFx's per-tick limit. */
    public static final StreamCodec<FriendlyByteBuf, PortFxPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), PortFxPayload::key, ByteBufCodecs.byteArray(1 << 20), PortFxPayload::data, PortFxPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Optional: a client or server without Extras (or with the feature off) still connects; it just shows no such effects. */
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC, PortFx::receive);
    }
}
