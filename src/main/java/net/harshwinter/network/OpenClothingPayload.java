package net.harshwinter.network;

import io.netty.buffer.ByteBuf;
import net.harshwinter.HarshWinter;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Клиент → сервер: открыть окно одежды. */
public record OpenClothingPayload() implements CustomPacketPayload {
    public static final Type<OpenClothingPayload> TYPE = new Type<>(HarshWinter.id("open_clothing"));
    public static final StreamCodec<ByteBuf, OpenClothingPayload> STREAM_CODEC = StreamCodec.unit(new OpenClothingPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
