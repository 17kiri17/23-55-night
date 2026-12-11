package net.harshwinter.network;

import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.blizzard.Severity;
import net.harshwinter.temperature.ClientTemperature;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("2");

        registrar.playToClient(TemperaturePayload.TYPE, TemperaturePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientTemperature.update(payload)));

        registrar.playToClient(BlizzardPayload.TYPE, BlizzardPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    BlizzardManager.clientIntensity = payload.intensity();
                    BlizzardManager.clientSeverity = Severity.byId(payload.severity());
                }));
    }

    private ModNetwork() {}
}
