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

    // ---- Блоки ----
    public static final DeferredItem<BlockItem> HEATER = ITEMS.registerSimpleBlockItem("heater", ModBlocks.HEATER);
    public static final DeferredItem<BlockItem> GREAT_STOVE = ITEMS.registerSimpleBlockItem("great_stove", ModBlocks.GREAT_STOVE);
    public static final DeferredItem<BlockItem> DRYING_RACK = ITEMS.registerSimpleBlockItem("drying_rack", ModBlocks.DRYING_RACK);

    private ModItems() {}
}
