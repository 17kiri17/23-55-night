package net.harshwinter.registry;

import net.harshwinter.HarshWinter;
import net.harshwinter.item.*;
import net.minecraft.core.Direction;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HarshWinter.MODID);

    // ---- Шкуры ----
    public static final DeferredItem<Item> FUR = ITEMS.registerSimpleItem("fur");
    public static final DeferredItem<Item> RAW_HIDE = ITEMS.registerSimpleItem("raw_hide");
    public static final DeferredItem<Item> RAW_PELT = ITEMS.registerSimpleItem("raw_pelt");

    // ---- Ножи для разделки ----
    public static final DeferredItem<KnifeItem> FLINT_KNIFE = ITEMS.register("flint_knife",
            () -> new KnifeItem(Tiers.STONE, new Item.Properties()
                    .durability(64)
                    .attributes(SwordItem.createAttributes(Tiers.STONE, 0, -1.8F))));
    public static final DeferredItem<KnifeItem> IRON_KNIFE = ITEMS.register("iron_knife",
            () -> new KnifeItem(Tiers.IRON, new Item.Properties()
                    .durability(250)
                    .attributes(SwordItem.createAttributes(Tiers.IRON, 0, -1.6F))));

    // ---- Меховая броня ----
    public static final DeferredItem<ArmorItem> FUR_HOOD = armor("fur_hood", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> FUR_COAT = armor("fur_coat", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> FUR_PANTS = armor("fur_pants", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> FUR_BOOTS = armor("fur_boots", ArmorItem.Type.BOOTS);

    private static DeferredItem<ArmorItem> armor(String name, ArmorItem.Type type) {
        return ITEMS.register(name, () -> new ArmorItem(ModArmorMaterials.FUR, type,
                new Item.Properties().durability(type.getDurability(8))));
    }

    // ---- Напитки ----
    public static final DeferredItem<Item> COLD_TEA = ITEMS.register("cold_tea",
            () -> new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> COLD_COCOA = ITEMS.register("cold_cocoa",
            () -> new Item(new Item.Properties().stacksTo(16)));

    public static final DeferredItem<HotDrinkItem> HOT_TEA = ITEMS.register("hot_tea",
            () -> new HotDrinkItem(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder()
                    .nutrition(2).saturationModifier(0.4F).alwaysEdible()
                    .effect(new MobEffectInstance(ModEffects.WARMTH, 20 * 180, 0), 1.0F)
                    .build())));
    public static final DeferredItem<HotDrinkItem> HOT_COCOA = ITEMS.register("hot_cocoa",
            () -> new HotDrinkItem(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder()
                    .nutrition(4).saturationModifier(0.6F).alwaysEdible()
                    .effect(new MobEffectInstance(ModEffects.WARMTH, 20 * 240, 1), 1.0F)
                    .build())));

    // ---- Огонь ----
    public static final DeferredItem<Item> TINDER = ITEMS.registerSimpleItem("tinder");
    public static final DeferredItem<FireDrillItem> FIRE_DRILL = ITEMS.register("fire_drill",
            () -> new FireDrillItem(new Item.Properties().durability(48)));
    public static final DeferredItem<StandingAndWallBlockItem> BURNT_TORCH = ITEMS.register("burnt_torch",
            () -> new StandingAndWallBlockItem(ModBlocks.BURNT_TORCH.get(), ModBlocks.BURNT_WALL_TORCH.get(),
                    new Item.Properties(), Direction.DOWN));

    // ---- Приборы ----
    public static final DeferredItem<HotWaterBottleItem> HOT_WATER_BOTTLE = ITEMS.register("hot_water_bottle",
            () -> new HotWaterBottleItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<ThermometerItem> THERMOMETER = ITEMS.register("thermometer",
            () -> new ThermometerItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<CalendarItem> CALENDAR = ITEMS.register("calendar",
            () -> new CalendarItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BarometerItem> BAROMETER = ITEMS.register("barometer",
            () -> new BarometerItem(new Item.Properties().stacksTo(1)));

    // ---- Еда ----
    public static final DeferredItem<Item> RAW_VENISON = ITEMS.register("raw_venison",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).build())));
    public static final DeferredItem<Item> COOKED_VENISON = ITEMS.register("cooked_venison",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8F).build())));
    /** Вяленое мясо — не портится. Делается на сушилке из любого сырого мяса или рыбы. */
    public static final DeferredItem<Item> JERKY = ITEMS.register("jerky",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).fast().build())));
    /** Ягодное варенье — не портится. */
    public static final DeferredItem<HotDrinkItem> BERRY_JAM = ITEMS.register("berry_jam",
            () -> new HotDrinkItem(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder()
                    .nutrition(6).saturationModifier(0.5F).build()), false));
    /** Гниль — во что превращается испортившаяся еда. Годится в компостер. */
    public static final DeferredItem<Item> SPOILED_FOOD = ITEMS.registerSimpleItem("spoiled_food");
    public static final DeferredItem<Item> ANIMAL_FAT = ITEMS.registerSimpleItem("animal_fat");

    // ---- Вода ----
    public static final DeferredItem<HotDrinkItem> BOILED_WATER = ITEMS.register("boiled_water",
            () -> new HotDrinkItem(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder()
                    .nutrition(0).saturationModifier(0.0F).alwaysEdible().build())));
    public static final DeferredItem<Item> SNOW_BOTTLE = ITEMS.register("snow_bottle",
            () -> new Item(new Item.Properties().stacksTo(16)));

    // ---- Медицина ----
    public static final DeferredItem<Item> HERBAL_BREW = ITEMS.register("herbal_brew",
            () -> new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<HotDrinkItem> HERBAL_TEA = ITEMS.register("herbal_tea",
            () -> new HotDrinkItem(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder()
                    .nutrition(1).saturationModifier(0.2F).alwaysEdible()
                    .effect(new MobEffectInstance(ModEffects.WARMTH, 20 * 60, 0), 1.0F).build())));
    public static final DeferredItem<MedicineItem> FROSTBITE_SALVE = ITEMS.register("frostbite_salve",
            () -> new MedicineItem(MedicineItem.Kind.SALVE, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<MedicineItem> BANDAGE = ITEMS.register("bandage",
            () -> new MedicineItem(MedicineItem.Kind.BANDAGE, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<MedicineItem> CHARCOAL_PILLS = ITEMS.register("charcoal_pills",
            () -> new MedicineItem(MedicineItem.Kind.PILLS, new Item.Properties().stacksTo(32)));

    // ---- Быт ----
    public static final DeferredItem<Item> FIREWOOD = ITEMS.registerSimpleItem("firewood");
    /** Меховое одеяло: если лежит в инвентаре, во сне теплее на 12 °C. */
    public static final DeferredItem<Item> FUR_BLANKET = ITEMS.register("fur_blanket",
            () -> new Item(new Item.Properties().stacksTo(1)));
    /** Снегоступы: привязываются к любым ботинкам на верстаке, по глубокому снегу не вязнешь. */
    public static final DeferredItem<Item> SNOWSHOES = ITEMS.register("snowshoes",
            () -> new Item(new Item.Properties().stacksTo(1)));

    // ---- Собаки и сани ----
    public static final DeferredItem<Item> DOG_HARNESS = ITEMS.register("dog_harness",
            () -> new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<AnimalArmorItem> WOLF_COAT = ITEMS.register("wolf_coat",
            () -> new AnimalArmorItem(ModArmorMaterials.FUR, AnimalArmorItem.BodyType.CANINE, false,
                    new Item.Properties().durability(96)));
    public static final DeferredItem<SledItem> SLED = ITEMS.register("sled",
            () -> new SledItem(new Item.Properties().stacksTo(1)));

    // ---- Яйца призыва ----
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> DEER_SPAWN_EGG =
            ITEMS.register("deer_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.DEER, 0x8B5A2B, 0xE8D8C0, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> BOAR_SPAWN_EGG =
            ITEMS.register("boar_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.BOAR, 0x3D2B1F, 0xC8B89A, new Item.Properties()));

    // ---- Котелок и рыбалка ----
    public static final DeferredItem<SoupItem> VEGETABLE_SOUP = soup("vegetable_soup", 7, 0.7F);
    public static final DeferredItem<SoupItem> MEAT_STEW = soup("meat_stew", 10, 0.9F);
    public static final DeferredItem<SoupItem> FISH_SOUP = soup("fish_soup", 9, 0.8F);
    public static final DeferredItem<SoupItem> PORRIDGE = soup("porridge", 7, 0.6F);

    private static DeferredItem<SoupItem> soup(String name, int nutrition, float saturation) {
        return ITEMS.register(name, () -> new SoupItem(new Item.Properties().stacksTo(4).food(
                new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build())));
    }

    public static final DeferredItem<IcePickItem> ICE_PICK = ITEMS.register("ice_pick",
            () -> new IcePickItem(new Item.Properties().durability(96)));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> BEAR_SPAWN_EGG =
            ITEMS.register("bear_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.BEAR, 0x5A3A22, 0x2A1A10, new Item.Properties()));

    // ---- Шкуры разных зверей ----
    public static final DeferredItem<Item> RAW_WOLF_PELT = ITEMS.registerSimpleItem("raw_wolf_pelt");
    public static final DeferredItem<Item> RAW_FOX_PELT = ITEMS.registerSimpleItem("raw_fox_pelt");
    public static final DeferredItem<Item> RAW_BEAR_PELT = ITEMS.registerSimpleItem("raw_bear_pelt");
    public static final DeferredItem<Item> RAW_POLAR_PELT = ITEMS.registerSimpleItem("raw_polar_pelt");
    public static final DeferredItem<Item> WOLF_FUR = ITEMS.registerSimpleItem("wolf_fur");
    public static final DeferredItem<Item> FOX_FUR = ITEMS.registerSimpleItem("fox_fur");
    public static final DeferredItem<Item> BEAR_FUR = ITEMS.registerSimpleItem("bear_fur");
    public static final DeferredItem<Item> POLAR_FUR = ITEMS.registerSimpleItem("polar_fur");

    // ---- Одежда под бронёй ----
    public static final DeferredItem<ClothingItem> FUR_HAT = clothing("fur_hat", net.harshwinter.survival.Clothing.Slot.HAT);
    public static final DeferredItem<ClothingItem> FUR_SCARF = clothing("fur_scarf", net.harshwinter.survival.Clothing.Slot.SCARF);
    public static final DeferredItem<ClothingItem> FUR_JACKET = clothing("fur_jacket", net.harshwinter.survival.Clothing.Slot.JACKET);
    public static final DeferredItem<ClothingItem> FUR_TROUSERS = clothing("fur_trousers", net.harshwinter.survival.Clothing.Slot.PANTS);
    public static final DeferredItem<ClothingItem> FELT_BOOTS = clothing("felt_boots", net.harshwinter.survival.Clothing.Slot.BOOTS);

    private static DeferredItem<ClothingItem> clothing(String name, net.harshwinter.survival.Clothing.Slot slot) {
        return ITEMS.register(name, () -> new ClothingItem(slot, new Item.Properties().stacksTo(1)));
    }

    // ---- Оружие ----
    public static final DeferredItem<net.harshwinter.weapon.SpearItem> WOODEN_SPEAR = ITEMS.register("wooden_spear",
            () -> new net.harshwinter.weapon.SpearItem(4.0F, -2.8F, 5.0F, 2.0F, 1.0F, new Item.Properties().durability(60)));
    public static final DeferredItem<net.harshwinter.weapon.SpearItem> FLINT_SPEAR = ITEMS.register("flint_spear",
            () -> new net.harshwinter.weapon.SpearItem(5.0F, -2.8F, 7.0F, 2.2F, 1.0F, new Item.Properties().durability(130)));
    public static final DeferredItem<net.harshwinter.weapon.SpearItem> IRON_SPEAR = ITEMS.register("iron_spear",
            () -> new net.harshwinter.weapon.SpearItem(6.0F, -2.8F, 9.0F, 2.5F, 1.0F, new Item.Properties().durability(260)));
    /** Рогатина: тяжёлое охотничье копьё только для ближнего боя, бьёт далеко, +50% урона по крупному зверю. */
    public static final DeferredItem<net.harshwinter.weapon.SpearItem> BOAR_SPEAR = ITEMS.register("boar_spear",
            () -> new net.harshwinter.weapon.SpearItem(8.0F, -3.0F, 0.0F, 0.0F, 1.5F, 0.5F, new Item.Properties().durability(300)));
    /** Дубина: медленная, но сильно отбрасывает. */
    public static final DeferredItem<net.harshwinter.weapon.SpearItem> CLUB = ITEMS.register("club",
            () -> new net.harshwinter.weapon.SpearItem(6.0F, -3.3F, 0.0F, 0.0F, 0.0F, 1.2F, new Item.Properties().durability(120)));
    public static final DeferredItem<net.harshwinter.weapon.SlingshotItem> SLINGSHOT = ITEMS.register("slingshot",
            () -> new net.harshwinter.weapon.SlingshotItem(new Item.Properties().durability(200)));
    public static final DeferredItem<Item> PEBBLE = ITEMS.registerSimpleItem("pebble");
    public static final DeferredItem<net.harshwinter.weapon.BolaItem> BOLA = ITEMS.register("bola",
            () -> new net.harshwinter.weapon.BolaItem(new Item.Properties().stacksTo(16)));

    // ---- Блоки ----
    public static final DeferredItem<BlockItem> HEATER = ITEMS.registerSimpleBlockItem("heater", ModBlocks.HEATER);
    public static final DeferredItem<BlockItem> GREAT_STOVE = ITEMS.registerSimpleBlockItem("great_stove", ModBlocks.GREAT_STOVE);
    public static final DeferredItem<BlockItem> DRYING_RACK = ITEMS.registerSimpleBlockItem("drying_rack", ModBlocks.DRYING_RACK);
    public static final DeferredItem<BlockItem> CHIMNEY = ITEMS.registerSimpleBlockItem("chimney", ModBlocks.CHIMNEY);
    /** Сосулька: можно повесить обратно или погрызть вместо воды (холодно!). */
    public static final DeferredItem<BlockItem> ICICLE = ITEMS.register("icicle",
            () -> new BlockItem(ModBlocks.ICICLE.get(), new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(0).saturationModifier(0.0F).alwaysEdible().fast().build())));
    public static final DeferredItem<BlockItem> SNOW_BRICKS = ITEMS.registerSimpleBlockItem("snow_bricks", ModBlocks.SNOW_BRICKS);
    public static final DeferredItem<BlockItem> ICE_BRICKS = ITEMS.registerSimpleBlockItem("ice_bricks", ModBlocks.ICE_BRICKS);
    public static final DeferredItem<BlockItem> FELT_LINING = ITEMS.registerSimpleBlockItem("felt_lining", ModBlocks.FELT_LINING);
    public static final DeferredItem<BlockItem> CHOPPING_BLOCK = ITEMS.registerSimpleBlockItem("chopping_block", ModBlocks.CHOPPING_BLOCK);
    public static final DeferredItem<BlockItem> WOODPILE = ITEMS.registerSimpleBlockItem("woodpile", ModBlocks.WOODPILE);
    public static final DeferredItem<BlockItem> COOLER = ITEMS.registerSimpleBlockItem("cooler", ModBlocks.COOLER);
    public static final DeferredItem<BlockItem> COOKING_POT = ITEMS.registerSimpleBlockItem("cooking_pot", ModBlocks.COOKING_POT);
    public static final DeferredItem<BlockItem> OIL_LAMP = ITEMS.registerSimpleBlockItem("oil_lamp", ModBlocks.OIL_LAMP);

    private ModItems() {}
}
