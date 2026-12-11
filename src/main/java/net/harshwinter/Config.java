package net.harshwinter;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Настройки мода: config/harshwinter-common.toml */
public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    // ---- Температура ----
    public static final ModConfigSpec.DoubleValue TEMPERATURE_OFFSET = B
            .comment("Сдвиг температуры всего мира в °C. Отрицательное значение — ещё суровее.")
            .defineInRange("temperature.globalOffset", 0.0, -40.0, 40.0);

    public static final ModConfigSpec.DoubleValue COMFORT_TEMPERATURE = B
            .comment("Ощущаемая температура (°C), ниже которой персонаж начинает остывать.")
            .defineInRange("temperature.comfort", 12.0, -30.0, 40.0);

    public static final ModConfigSpec.DoubleValue COLD_SPEED = B
            .comment("Множитель скорости остывания тела.")
            .defineInRange("temperature.coldSpeed", 1.0, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue WARM_SPEED = B
            .comment("Множитель скорости согревания тела.")
            .defineInRange("temperature.warmSpeed", 1.0, 0.0, 10.0);

    public static final ModConfigSpec.BooleanValue FREEZE_DAMAGE = B
            .comment("Наносить урон при сильном переохлаждении.")
            .define("temperature.freezeDamage", true);

    // ---- Бури ----
    public static final ModConfigSpec.BooleanValue BLIZZARDS = B
            .comment("Включить снежные бури.")
            .define("blizzard.enabled", true);

    public static final ModConfigSpec.IntValue BLIZZARD_MIN_INTERVAL = B
            .comment("Минимальная пауза между бурями (тики, 24000 = сутки).")
            .defineInRange("blizzard.minInterval", 24000, 1200, 10_000_000);

    public static final ModConfigSpec.IntValue BLIZZARD_MAX_INTERVAL = B
            .comment("Максимальная пауза между бурями (тики).")
            .defineInRange("blizzard.maxInterval", 60000, 1200, 10_000_000);

    public static final ModConfigSpec.IntValue BLIZZARD_MIN_DURATION = B
            .comment("Минимальная длительность бури (тики, 1200 = минута).")
            .defineInRange("blizzard.minDuration", 3600, 200, 1_000_000);

    public static final ModConfigSpec.IntValue BLIZZARD_MAX_DURATION = B
            .comment("Максимальная длительность бури (тики).")
            .defineInRange("blizzard.maxDuration", 9600, 200, 1_000_000);

    public static final ModConfigSpec.BooleanValue SNOW_ACCUMULATION = B
            .comment("Буря засыпает мир снегом и замораживает воду.")
            .define("blizzard.snowAccumulation", true);

    public static final ModConfigSpec.IntValue MAX_SNOW_LAYERS = B
            .comment("Максимальная высота сугробов, которую насыпает буря (слоёв, 8 = целый блок).")
            .defineInRange("blizzard.maxSnowLayers", 4, 1, 8);

    public static final ModConfigSpec.IntValue SNOW_PLACEMENTS_PER_TICK = B
            .comment("Сколько попыток насыпать снег делается за тик вокруг каждого игрока.")
            .defineInRange("blizzard.snowPlacementsPerTick", 6, 0, 64);

    // ---- Интерфейс ----
    public static final ModConfigSpec.BooleanValue SHOW_HUD = B
            .comment("Показывать термометр у хотбара.")
            .define("client.showThermometer", true);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}
}
