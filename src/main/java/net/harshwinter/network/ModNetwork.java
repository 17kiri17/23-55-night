package net.harshwinter.network;

import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.blizzard.Severity;
import net.harshwinter.temperature.ClientTemperature;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("4");

        registrar.playToClient(TemperaturePayload.TYPE, TemperaturePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientTemperature.update(payload)));

        registrar.playToClient(StatusPayload.TYPE, StatusPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    ClientTemperature.thirst = payload.thirst();
                    ClientTemperature.frostbite = payload.frostbite();
                    ClientTemperature.roomIssue = payload.roomIssue();
                }));

        registrar.playToServer(OpenClothingPayload.TYPE, OpenClothingPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer p) {
                        p.openMenu(new net.minecraft.world.SimpleMenuProvider(
                                (id, inv, pl) -> net.harshwinter.survival.ClothingMenu.server(id, inv),
                                net.minecraft.network.chat.Component.translatable("container.harshwinter.clothing")));
                    }
                }));

        registrar.playToServer(DrinkPayload.TYPE, DrinkPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer p) {
                        net.harshwinter.survival.Thirst.drinkFromWorld(p);
                    }
                }));

        registrar.playToClient(DisasterPayload.TYPE, DisasterPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    net.harshwinter.disaster.Disasters.clientType = net.harshwinter.disaster.Disasters.Type.byId(payload.kind());
                    net.harshwinter.disaster.Disasters.clientIntensity = payload.intensity();
                }));

        registrar.playToClient(BlizzardPayload.TYPE, BlizzardPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    BlizzardManager.clientIntensity = payload.intensity();
                    BlizzardManager.clientSeverity = Severity.byId(payload.severity());
                }));
    }

    /** Отправить игроку, только если его клиент знает этот пакет (иначе — тихо пропустить). */
    public static void send(net.minecraft.server.level.ServerPlayer player,
                            net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        if (player.connection != null && player.connection.hasChannel(payload.type())) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payload);
        }
    }

    public static void sendToDimension(net.minecraft.server.level.ServerLevel level,
                                       net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        for (net.minecraft.server.level.ServerPlayer p : level.players()) send(p, payload);
    }

    private ModNetwork() {}
}
