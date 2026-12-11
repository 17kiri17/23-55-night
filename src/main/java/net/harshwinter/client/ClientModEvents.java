package net.harshwinter.client;

import net.harshwinter.HarshWinter;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = HarshWinter.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientModEvents {

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.HOTBAR, HarshWinter.id("frost"), ThermometerHud::renderFrost);
        event.registerAbove(VanillaGuiLayers.HOTBAR, HarshWinter.id("thermometer"), ThermometerHud::renderThermometer);
        event.registerAbove(VanillaGuiLayers.FOOD_LEVEL, HarshWinter.id("thirst"), ThermometerHud::renderThirst);
    }

    private ClientModEvents() {}
}
