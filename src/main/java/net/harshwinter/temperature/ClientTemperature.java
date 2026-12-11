package net.harshwinter.temperature;

import net.harshwinter.network.TemperaturePayload;

/**
 * Последние данные о температуре, полученные клиентом от сервера.
 * Обычный класс без клиентских импортов, чтобы его безопасно можно было трогать из обработчика пакета.
 */
public final class ClientTemperature {
    public static float body = TemperatureLogic.NORMAL_BODY_TEMP;
    public static float ambient = 15.0F;
    public static float feelsLike = 15.0F;
    public static float shelter = 0.0F;
    public static Shelter.Material material = Shelter.Material.OTHER;
    public static float armor = 0.0F;
    public static boolean received = false;

    public static void update(TemperaturePayload p) {
        body = p.body();
        ambient = p.ambient();
        feelsLike = p.feelsLike();
        shelter = p.shelter();
        Shelter.Material[] all = Shelter.Material.values();
        material = all[Math.floorMod(p.material(), all.length)];
        armor = p.armor();
        received = true;
    }

    public static void reset() {
        body = TemperatureLogic.NORMAL_BODY_TEMP;
        shelter = 0.0F;
        received = false;
    }

    private ClientTemperature() {}
}
