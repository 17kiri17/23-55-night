package net.harshwinter.network;

import io.netty.buffer.ByteBuf;
import net.harshwinter.HarshWinter;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Сервер → клиент: показатели температуры игрока (раз в секунду). */
public record TemperaturePayload(float body, float ambient, float feelsLike, float shelter, byte material,
                                 float armor, boolean inRoom, float roomHeat, float roomTarget, int roomVolume,
                                 boolean greenhouse, int daysPerSeason, boolean seasons)
        implements CustomPacketPayload {

    public static final Type<TemperaturePayload> TYPE = new Type<>(HarshWinter.id("temperature"));

    public static final StreamCodec<ByteBuf, TemperaturePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeFloat(p.body);
                buf.writeFloat(p.ambient);
                buf.writeFloat(p.feelsLike);
                buf.writeFloat(p.shelter);
                buf.writeByte(p.material);
                buf.writeFloat(p.armor);
                buf.writeBoolean(p.inRoom);
                buf.writeFloat(p.roomHeat);
                buf.writeFloat(p.roomTarget);
                buf.writeInt(p.roomVolume);
                buf.writeBoolean(p.greenhouse);
                buf.writeInt(p.daysPerSeason);
                buf.writeBoolean(p.seasons);
            },
            buf -> new TemperaturePayload(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    buf.readByte(), buf.readFloat(), buf.readBoolean(), buf.readFloat(), buf.readFloat(), buf.readInt(),
                    buf.readBoolean(), buf.readInt(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
