package net.harshwinter.network;

import io.netty.buffer.ByteBuf;
import net.harshwinter.HarshWinter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Сервер → клиент: сила снежной бури (0 — бури нет) и её уровень. */
public record BlizzardPayload(float intensity, byte severity) implements CustomPacketPayload {

    public static final Type<BlizzardPayload> TYPE = new Type<>(HarshWinter.id("blizzard"));

    public static final StreamCodec<ByteBuf, BlizzardPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, BlizzardPayload::intensity,
            ByteBufCodecs.BYTE, BlizzardPayload::severity,
            BlizzardPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
