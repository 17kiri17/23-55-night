package net.harshwinter.registry;

import net.harshwinter.HarshWinter;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, HarshWinter.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.harshwinter"))
                    .icon(() -> new ItemStack(ModItems.FUR_COAT.get()))
                    .displayItems((params, out) -> {
                        out.accept(ModItems.FLINT_KNIFE.get());
                        out.accept(ModItems.IRON_KNIFE.get());
                        out.accept(ModItems.RAW_HIDE.get());
                        out.accept(ModItems.RAW_PELT.get());
                        out.accept(ModItems.FUR.get());
                        out.accept(ModItems.DRYING_RACK.get());
                        out.accept(ModItems.FUR_HOOD.get());
                        out.accept(ModItems.FUR_COAT.get());
                        out.accept(ModItems.FUR_PANTS.get());
                        out.accept(ModItems.FUR_BOOTS.get());
                        out.accept(ModItems.COLD_TEA.get());
                        out.accept(ModItems.HOT_TEA.get());
                        out.accept(ModItems.COLD_COCOA.get());
                        out.accept(ModItems.HOT_COCOA.get());
                        out.accept(ModItems.HOT_WATER_BOTTLE.get());
                        ItemStack hot = new ItemStack(ModItems.HOT_WATER_BOTTLE.get());
                        hot.set(ModDataComponents.HEAT.get(),
                                net.harshwinter.item.HotWaterBottleItem.MAX_HEAT);
                        out.accept(hot);
                        out.accept(ModItems.TINDER.get());
                        out.accept(ModItems.FELT_LINING.get());
                        out.accept(ModItems.ICICLE.get());
                        out.accept(ModItems.SNOW_BRICKS.get());
                        out.accept(ModItems.ICE_BRICKS.get());
                        out.accept(ModItems.FIRE_DRILL.get());
                        out.accept(ModItems.BURNT_TORCH.get());
                        out.accept(ModItems.HEATER.get());
                        out.accept(ModItems.GREAT_STOVE.get());
                        out.accept(ModItems.THERMOMETER.get());
                        out.accept(ModItems.CALENDAR.get());
                        out.accept(ModItems.BAROMETER.get());
                        for (var it : new net.minecraft.world.level.ItemLike[]{
                                ModItems.RAW_VENISON.get(), ModItems.COOKED_VENISON.get(), ModItems.JERKY.get(),
                                ModItems.BERRY_JAM.get(), ModItems.SPOILED_FOOD.get(), ModItems.ANIMAL_FAT.get(),
                                ModItems.SNOW_BOTTLE.get(), ModItems.BOILED_WATER.get(),
                                ModItems.HERBAL_BREW.get(), ModItems.HERBAL_TEA.get(), ModItems.FROSTBITE_SALVE.get(),
                                ModItems.BANDAGE.get(), ModItems.CHARCOAL_PILLS.get(),
                                ModItems.FIREWOOD.get(), ModItems.CHOPPING_BLOCK.get(), ModItems.WOODPILE.get(),
                                ModItems.CHIMNEY.get(), ModItems.OIL_LAMP.get(), ModItems.FUR_BLANKET.get(),
                                ModItems.SNOWSHOES.get(), ModItems.DOG_HARNESS.get(), ModItems.WOLF_COAT.get(),
                                ModItems.SLED.get(), ModItems.DEER_SPAWN_EGG.get(), ModItems.BOAR_SPAWN_EGG.get(),
                                ModItems.BEAR_SPAWN_EGG.get(), ModItems.COOLER.get(), ModItems.COOKING_POT.get(),
                                ModItems.VEGETABLE_SOUP.get(), ModItems.MEAT_STEW.get(), ModItems.FISH_SOUP.get(),
                                ModItems.PORRIDGE.get(), ModItems.ICE_PICK.get(),
                                ModItems.RAW_WOLF_PELT.get(), ModItems.WOLF_FUR.get(), ModItems.RAW_FOX_PELT.get(), ModItems.FOX_FUR.get(),
                                ModItems.RAW_BEAR_PELT.get(), ModItems.BEAR_FUR.get(), ModItems.RAW_POLAR_PELT.get(), ModItems.POLAR_FUR.get(),
                                ModItems.WOODEN_SPEAR.get(), ModItems.FLINT_SPEAR.get(), ModItems.IRON_SPEAR.get(), ModItems.BOAR_SPEAR.get(),
                                ModItems.CLUB.get(), ModItems.SLINGSHOT.get(), ModItems.PEBBLE.get(), ModItems.BOLA.get()}) {
                            out.accept(it);
                        }
                        out.accept(net.harshwinter.survival.Journal.create());
                        // одежда под бронёй из всех материалов
                        for (net.harshwinter.survival.Clothing.Material m : net.harshwinter.survival.Clothing.Material.values()) {
                            for (net.harshwinter.survival.Clothing.Slot sl : net.harshwinter.survival.Clothing.Slot.values()) {
                                ItemStack c = new ItemStack(net.harshwinter.recipe.ClothingRecipe.itemFor(sl));
                                c.set(ModDataComponents.CLOTH_MATERIAL.get(), m.key);
                                out.accept(c);
                            }
                        }
                    })
                    .build());

    private ModCreativeTabs() {}
}
