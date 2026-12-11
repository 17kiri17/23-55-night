package net.harshwinter.network;

import io.netty.buffer.ByteBuf;
import net.harshwinter.HarshWinter;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Клиент → сервер: попить из воды, на которую смотрит игрок (ПКМ пустой рукой). */
public record DrinkPayload() implements CustomPacketPayload {
    public static final Type<DrinkPayload> TYPE = new Type<>(HarshWinter.id("drink"));
    public static final StreamCodec<ByteBuf, DrinkPayload> STREAM_CODEC = StreamCodec.unit(new DrinkPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
