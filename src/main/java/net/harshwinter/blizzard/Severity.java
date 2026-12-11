package net.harshwinter.blizzard;

import net.minecraft.ChatFormatting;

/** Сила бури. */
public enum Severity {
    /** Метель: прохладно, немного снега. */
    WEAK("weak", 10.0F, 4.0F, 0.65F, 2, 4, 40, ChatFormatting.GRAY),
    /** Снежная буря: очень холодно, сугробы, костры на улице гаснут. */
    STRONG("strong", 20.0F, 8.0F, 1.0F, 5, 10, 22, ChatFormatting.AQUA),
    /** Ледяной шторм: смертельный холод, ветер сбивает с ног, сугробы до двух блоков. */
    EXTREME("extreme", 32.0F, 12.0F, 1.3F, 16, 22, 10, ChatFormatting.DARK_AQUA);

    public final String key;
    /** Холод под открытым небом, °C. */
    public final float outdoorCold;
    /** Холод, просачивающийся в помещение, °C (уменьшается изоляцией). */
    public final float indoorCold;
    /** Множитель длительности. */
    public final float duration;
    /** Максимальная высота сугробов в слоях (8 = блок, 16 = два блока). */
    public final int maxSnow;
    /** Попыток насыпать снег за тик вокруг каждого игрока. */
    public final int snowRate;
    /** Дальность видимости в тумане, блоков. */
    public final int fogDistance;
    public final ChatFormatting color;

    Severity(String key, float outdoorCold, float indoorCold, float duration, int maxSnow, int snowRate,
             int fogDistance, ChatFormatting color) {
        this.key = key;
        this.outdoorCold = outdoorCold;
        this.indoorCold = indoorCold;
        this.duration = duration;
        this.maxSnow = maxSnow;
        this.snowRate = snowRate;
        this.fogDistance = fogDistance;
        this.color = color;
    }

    public String translationKey() {
        return "blizzard.harshwinter." + key;
    }

    public static Severity byId(int id) {
        Severity[] v = values();
        return v[Math.floorMod(id, v.length)];
    }
}
