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

    // ---- Сезоны ----
    public static final ModConfigSpec.BooleanValue SEASONS = B
            .comment("Включить смену времён года. Мир начинается с весны.")
            .define("seasons.enabled", true);
    public static final ModConfigSpec.IntValue DAYS_PER_SEASON = B
            .comment("Длина одного сезона в игровых сутках.")
            .defineInRange("seasons.daysPerSeason", 6, 1, 100);
    public static final ModConfigSpec.BooleanValue SEASONAL_CROPS = B
            .comment("Урожай растёт только в свой сезон и в тепле (или в теплице).")
            .define("seasons.seasonalCrops", true);
    public static final ModConfigSpec.BooleanValue FROST_KILLS_CROPS = B
            .comment("Сильный мороз может погубить посевы на открытом воздухе.")
            .define("seasons.frostKillsCrops", true);

    // ---- Бури ----
    public static final ModConfigSpec.BooleanValue BLIZZARDS = B
            .comment("Включить снежные бури.")
            .define("blizzard.enabled", true);
    public static final ModConfigSpec.IntValue BLIZZARD_MIN_INTERVAL = B
            .comment("Минимальная пауза между бурями (тики, 24000 = сутки). Зимой бури в 2 раза чаще.")
            .defineInRange("blizzard.minInterval", 24000, 1200, 10_000_000);
    public static final ModConfigSpec.IntValue BLIZZARD_MAX_INTERVAL = B
            .comment("Максимальная пауза между бурями (тики).")
            .defineInRange("blizzard.maxInterval", 60000, 1200, 10_000_000);
    public static final ModConfigSpec.IntValue BLIZZARD_MIN_DURATION = B
            .comment("Минимальная длительность сильной бури (тики). Слабые короче, ледяной шторм длиннее.")
            .defineInRange("blizzard.minDuration", 4800, 200, 1_000_000);
    public static final ModConfigSpec.IntValue BLIZZARD_MAX_DURATION = B
            .comment("Максимальная длительность сильной бури (тики).")
            .defineInRange("blizzard.maxDuration", 8400, 200, 1_000_000);
    public static final ModConfigSpec.BooleanValue SNOW_ACCUMULATION = B
            .comment("Буря засыпает мир снегом и замораживает воду, весной и летом снег тает.")
            .define("blizzard.snowAccumulation", true);
    public static final ModConfigSpec.DoubleValue SNOW_AMOUNT = B
            .comment("Множитель количества снега, который насыпают бури.")
            .defineInRange("blizzard.snowAmount", 1.0, 0.0, 5.0);

    // ---- Огонь ----
    public static final ModConfigSpec.BooleanValue CAMPFIRE_FUEL = B
            .comment("Костры ставятся потухшими, их надо разжечь и подкидывать топливо. Без топлива и в бурю гаснут.")
            .define("fire.campfiresNeedFuel", true);
    public static final ModConfigSpec.BooleanValue TORCHES_BURN_OUT = B
            .comment("Поставленные факелы со временем прогорают, в бурю и под дождём быстрее.")
            .define("fire.torchesBurnOut", true);
    public static final ModConfigSpec.IntValue TORCH_BURN_TIME = B
            .comment("Сколько горит факел в хорошую погоду (тики, 24000 = сутки).")
            .defineInRange("fire.torchBurnTime", 36000, 200, 10_000_000);

    // ---- Охота ----
    public static final ModConfigSpec.BooleanValue KNIFE_FOR_HIDES = B
            .comment("Кожу и мех можно получить только ножом для разделки (сырые шкуры, потом сушка).")
            .define("hunting.knifeForHides", true);

    public static final ModConfigSpec.BooleanValue STRUCTURAL_COLLAPSE = B
            .comment("Постройки игрока без опоры обрушаются (земля держит только столбом, дерево — пролёт до 6 блоков).")
            .define("buildings.structuralCollapse", true);

    // ---- Интерфейс ----
    public static final ModConfigSpec.BooleanValue SHOW_HUD = B
            .comment("Показывать термометр у хотбара.")
            .define("client.showThermometer", true);

    public static final ModConfigSpec.BooleanValue ICING = B
            .comment("Обледенение: в мороз на постройках нарастает наледь, окна покрываются инеем, двери и люки примерзают.")
            .define("icing.enabled", true);

    public static final ModConfigSpec.BooleanValue ROOF_SNOW = B
            .comment("Снег на крыше: если его не счищать, слабая крыша проваливается.")
            .define("buildings.roofSnow", true);
    public static final ModConfigSpec.BooleanValue FROZEN_GROUND = B
            .comment("Промёрзшая земля: в мороз верхний слой земли копается медленно и не пашется.")
            .define("world.frozenGround", true);
    public static final ModConfigSpec.BooleanValue TREE_FELLING = B
            .comment("Если срубить ствол дерева у основания, всё дерево падает.")
            .define("buildings.treeFelling", true);
    public static final ModConfigSpec.BooleanValue CRUSHING = B
            .comment("Слабые блоки (стекло, листва, шерсть, снег) ломаются под тяжестью построек сверху.")
            .define("buildings.crushing", true);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}
}
