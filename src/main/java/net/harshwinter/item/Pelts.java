package net.harshwinter.item;

import net.harshwinter.HarshWinter;
import net.harshwinter.block.DryingRackBlock;
import net.harshwinter.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Сырые шкуры разных зверей и что из них получается на сушилке. */
public final class Pelts {
    /** Все сырые шкуры с мехом (вешаются на сушилку). */
    public static final TagKey<Item> RAW_PELTS = TagKey.create(Registries.ITEM, HarshWinter.id("raw_pelts"));
    /** Любой выделанный мех (для меховой брони, подкладки, попоны). */
    public static final TagKey<Item> FURS = TagKey.create(Registries.ITEM, HarshWinter.id("furs"));

    /** Что получится после сушки. */
    public static ItemStack dried(ItemStack raw) {
        if (raw.isEmpty()) return ItemStack.EMPTY;
        Item i = raw.getItem();
        if (i == ModItems.RAW_WOLF_PELT.get()) return new ItemStack(ModItems.WOLF_FUR.get());
        if (i == ModItems.RAW_FOX_PELT.get()) return new ItemStack(ModItems.FOX_FUR.get());
        if (i == ModItems.RAW_BEAR_PELT.get()) return new ItemStack(ModItems.BEAR_FUR.get());
        if (i == ModItems.RAW_POLAR_PELT.get()) return new ItemStack(ModItems.POLAR_FUR.get());
        if (i == ModItems.RAW_PELT.get()) return new ItemStack(ModItems.FUR.get());
        if (i == ModItems.RAW_HIDE.get()) return new ItemStack(Items.LEATHER);
        if (raw.is(DryingRackBlock.JERKY_MEAT)) return new ItemStack(ModItems.JERKY.get());
        return ItemStack.EMPTY;
    }

    private Pelts() {}
}
