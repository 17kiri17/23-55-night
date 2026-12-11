package net.harshwinter.registry;

import net.harshwinter.HarshWinter;
import net.harshwinter.item.HotDrinkItem;
import net.harshwinter.item.HotWaterBottleItem;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HarshWinter.MODID);

    public static final DeferredItem<Item> FUR = ITEMS.registerSimpleItem("fur");

    // ---- Меховая броня ----
    public static final DeferredItem<ArmorItem> FUR_HOOD = ITEMS.register("fur_hood",
            () -> new ArmorItem(ModArmorMaterials.FUR, ArmorItem.Type.HELMET,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(8))));
    public static final DeferredItem<ArmorItem> FUR_COAT = ITEMS.register("fur_coat",
            () -> new ArmorItem(ModArmorMaterials.FUR, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(8))));
    public static final DeferredItem<ArmorItem> FUR_PANTS = ITEMS.register("fur_pants",
            () -> new ArmorItem(ModArmorMaterials.FUR, ArmorItem.Type.LEGGINGS,
                    new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(8))));
    public static final DeferredItem<ArmorItem> FUR_BOOTS = ITEMS.register("fur_boots",
            () -> new ArmorItem(ModArmorMaterials.FUR, ArmorItem.Type.BOOTS,
                    new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(8))));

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

    // ---- Грелка ----
    public static final DeferredItem<HotWaterBottleItem> HOT_WATER_BOTTLE = ITEMS.register("hot_water_bottle",
            () -> new HotWaterBottleItem(new Item.Properties().stacksTo(1)));

    // ---- Печка ----
    public static final DeferredItem<BlockItem> HEATER = ITEMS.registerSimpleBlockItem("heater", ModBlocks.HEATER);

    private ModItems() {}
}
