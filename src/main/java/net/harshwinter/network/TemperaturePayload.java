package net.harshwinter.network;

import io.netty.buffer.ByteBuf;
import net.harshwinter.HarshWinter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Сервер → клиент: текущие показатели температуры игрока (раз в секунду). */
public record TemperaturePayload(float body, float ambient, float feelsLike, float shelter,
                                 byte material, float armor) implements CustomPacketPayload {

    public static final Type<TemperaturePayload> TYPE = new Type<>(HarshWinter.id("temperature"));

    public static final StreamCodec<ByteBuf, TemperaturePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, TemperaturePayload::body,
            ByteBufCodecs.FLOAT, TemperaturePayload::ambient,
            ByteBufCodecs.FLOAT, TemperaturePayload::feelsLike,
            ByteBufCodecs.FLOAT, TemperaturePayload::shelter,
            ByteBufCodecs.BYTE, TemperaturePayload::material,
            ByteBufCodecs.FLOAT, TemperaturePayload::armor,
            TemperaturePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
