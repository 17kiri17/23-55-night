package net.harshwinter.network;

import io.netty.buffer.ByteBuf;
import net.harshwinter.HarshWinter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Сервер → клиент: текущее бедствие и его сила. */
public record DisasterPayload(byte type, float intensity) implements CustomPacketPayload {
    public static final Type<DisasterPayload> TYPE = new Type<>(HarshWinter.id("disaster"));
    public static final StreamCodec<ByteBuf, DisasterPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, DisasterPayload::type,
            ByteBufCodecs.FLOAT, DisasterPayload::intensity,
            DisasterPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
