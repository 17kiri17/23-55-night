package net.harshwinter.temperature;

import net.harshwinter.network.TemperaturePayload;

/**
 * Последние данные о температуре, полученные клиентом от сервера.
 * Обычный класс без клиентских импортов, его безопасно трогать из обработчика пакета.
 */
public final class ClientTemperature {
    public static float body = TemperatureLogic.NORMAL_BODY_TEMP;
    public static float ambient = 15.0F;
    public static float feelsLike = 15.0F;
    public static float shelter = 0.0F;
    public static Shelter.Material material = Shelter.Material.OTHER;
    public static float armor = 0.0F;
    public static boolean inRoom = false;
    public static float roomHeat = 0.0F;
    public static int roomVolume = 0;
    public static boolean greenhouse = false;
    public static int daysPerSeason = 6;
    public static boolean seasons = true;
    public static boolean received = false;
    public static float thirst = 20.0F;
    public static float frostbite = 0.0F;
    public static byte roomIssue = 0;
    public static float roomTarget = 0.0F;

    public static void update(TemperaturePayload p) {
        body = p.body();
        ambient = p.ambient();
        feelsLike = p.feelsLike();
        shelter = p.shelter();
        Shelter.Material[] all = Shelter.Material.values();
        material = all[Math.floorMod(p.material(), all.length)];
        armor = p.armor();
        inRoom = p.inRoom();
        roomHeat = p.roomHeat();
        roomTarget = p.roomTarget();
        roomVolume = p.roomVolume();
        greenhouse = p.greenhouse();
        daysPerSeason = Math.max(1, p.daysPerSeason());
        seasons = p.seasons();
        received = true;
    }

    public static void reset() {
        body = TemperatureLogic.NORMAL_BODY_TEMP;
        shelter = 0.0F;
        inRoom = false;
        received = false;
        thirst = 20.0F;
        frostbite = 0.0F;
        roomIssue = 0;
    }

    private ClientTemperature() {}
}
