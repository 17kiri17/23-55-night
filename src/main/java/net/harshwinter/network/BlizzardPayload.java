package net.harshwinter.network;

import io.netty.buffer.ByteBuf;
import net.harshwinter.HarshWinter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Сервер → клиент: сила снежной бури (0 — бури нет). */
public record BlizzardPayload(float intensity) implements CustomPacketPayload {

    public static final Type<BlizzardPayload> TYPE = new Type<>(HarshWinter.id("blizzard"));

    public static final StreamCodec<ByteBuf, BlizzardPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, BlizzardPayload::intensity,
            BlizzardPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
