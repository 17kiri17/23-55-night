package net.harshwinter.network;

import io.netty.buffer.ByteBuf;
import net.harshwinter.HarshWinter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Сервер → клиент: направление и сила ветра. */
public record WindPayload(float angle, float strength) implements CustomPacketPayload {
    public static final Type<WindPayload> TYPE = new Type<>(HarshWinter.id("wind"));
    public static final StreamCodec<ByteBuf, WindPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, WindPayload::angle,
            ByteBufCodecs.FLOAT, WindPayload::strength,
            WindPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
