package net.harshwinter.network;

import io.netty.buffer.ByteBuf;
import net.harshwinter.HarshWinter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Сервер → клиент: жажда, обморожение и проблема в комнате (0 — нет, 1 — дым, 2 — открытая дверь). */
public record StatusPayload(float thirst, float frostbite, byte roomIssue) implements CustomPacketPayload {
    public static final Type<StatusPayload> TYPE = new Type<>(HarshWinter.id("status"));

    public static final StreamCodec<ByteBuf, StatusPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, StatusPayload::thirst,
            ByteBufCodecs.FLOAT, StatusPayload::frostbite,
            ByteBufCodecs.BYTE, StatusPayload::roomIssue,
            StatusPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
