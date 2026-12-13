package net.harshwinter.temperature;

import net.harshwinter.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * Времена года. Считаются от игрового времени суток (/time set тоже влияет).
 * Год: весна → лето → осень → зима, мир начинается с весны.
 */
public final class Seasons {

    public enum Season {
        // Суровый климат: даже летом прохладно, но всё же теплее, чем зимой.
        SPRING("spring", 0.0F, ChatFormatting.GREEN),
        SUMMER("summer", 8.0F, ChatFormatting.YELLOW),
        AUTUMN("autumn", -4.0F, ChatFormatting.GOLD),
        WINTER("winter", -22.0F, ChatFormatting.AQUA);

        public final String key;
        /** Сдвиг температуры в этот сезон, °C. */
        public final float temperature;
        public final ChatFormatting color;

        Season(String key, float temperature, ChatFormatting color) {
            this.key = key;
            this.temperature = temperature;
            this.color = color;
        }

        public Season next() {
            return values()[(ordinal() + 1) % 4];
        }

        public Season previous() {
            return values()[(ordinal() + 3) % 4];
        }

        public String translationKey() {
            return "season.harshwinter." + key;
        }
    }

    /** Данные о дне года. */
    public record Date(Season season, int dayInSeason, int daysPerSeason, float progressInSeason) {
        public int daysLeft() {
            return daysPerSeason - dayInSeason;
        }
    }

    public static int daysPerSeason() {
        return Config.DAYS_PER_SEASON.get();
    }

    public static Date date(Level level) {
        return date(level.getDayTime(), daysPerSeason());
    }

    public static Date date(long dayTime, int perSeason) {
        if (!Config.SEASONS.get()) return new Date(Season.SPRING, 0, perSeason, 0.5F);
        long day = Math.floorDiv(dayTime, 24000L);
        int yearLen = perSeason * 4;
        int dayOfYear = (int) Math.floorMod(day, (long) yearLen);
        Season s = Season.values()[dayOfYear / perSeason];
        int dayIn = dayOfYear % perSeason;
        float progress = (dayIn + Math.floorMod(dayTime, 24000L) / 24000.0F) / perSeason;
        return new Date(s, dayIn, perSeason, progress);
    }

    public static Season season(Level level) {
        return date(level).season();
    }

    /** Температурный сдвиг сезона с плавным переходом в первые сутки нового сезона. */
    public static float temperatureOffset(Level level) {
        if (!Config.SEASONS.get()) return 0.0F;
        Date d = date(level);
        float firstDay = 1.0F / d.daysPerSeason();
        float blend = Mth.clamp(d.progressInSeason() / firstDay, 0.0F, 1.0F);
        return Mth.lerp(blend, d.season().previous().temperature, d.season().temperature);
    }

    private Seasons() {}
}
