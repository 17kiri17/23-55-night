package net.harshwinter.survival;

import net.harshwinter.item.ClothingItem;
import net.harshwinter.registry.ModAttachments;
import net.harshwinter.registry.ModDataComponents;
import net.harshwinter.registry.ModItems;
import net.minecraft.core.NonNullList;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Одежда под бронёй: 5 отдельных слотов (окно — клавиша K). Носится одновременно с обычной бронёй.
 * Тепло = база слота × качество материала. Качество зависит от того, насколько трудно добыть шкуру:
 * кролик (легко) < шерсть < кожа оленя < мех < волк < лиса < бурый медведь < белый медведь (редкий и опасный).
 */
public final class Clothing {

    public enum Slot {
        HAT("hat", 1.5F), SCARF("scarf", 1.0F), JACKET("jacket", 3.0F), PANTS("pants", 2.5F), BOOTS("boots", 1.5F);

        public final String key;
        public final float base;

        Slot(String key, float base) {
            this.key = key;
            this.base = base;
        }
    }

    public enum Material {
        RABBIT("rabbit", 1.0F, 0xC8B49A),
        WOOL("wool", 1.2F, 0xEDEDED),
        LEATHER("leather", 1.3F, 0x9A6438),
        FUR("fur", 1.6F, 0xD2BC96),
        WOLF("wolf", 2.0F, 0x9C968E),
        FOX("fox", 2.2F, 0xD8752E),
        BEAR("bear", 3.0F, 0x6A4628),
        POLAR("polar", 3.5F, 0xF6F4EE);

        public final String key;
        public final float quality;
        public final int color;

        Material(String key, float quality, int color) {
            this.key = key;
            this.quality = quality;
            this.color = color;
        }

        public static Material byKey(String k) {
            for (Material m : values()) if (m.key.equals(k)) return m;
            return RABBIT;
        }

        /** Из какого материала этот предмет (или null). */
        public static Material of(ItemStack s) {
            if (s.is(Items.RABBIT_HIDE)) return RABBIT;
            if (s.is(ItemTags.WOOL)) return WOOL;
            if (s.is(Items.LEATHER)) return LEATHER;
            if (s.is(ModItems.FUR.get())) return FUR;
            if (s.is(ModItems.WOLF_FUR.get())) return WOLF;
            if (s.is(ModItems.FOX_FUR.get())) return FOX;
            if (s.is(ModItems.BEAR_FUR.get())) return BEAR;
            if (s.is(ModItems.POLAR_FUR.get())) return POLAR;
            return null;
        }
    }

    public static Material material(ItemStack stack) {
        return Material.byKey(stack.getOrDefault(ModDataComponents.CLOTH_MATERIAL.get(), "rabbit"));
    }

    public static float warmth(ItemStack stack) {
        if (!(stack.getItem() instanceof ClothingItem c)) return 0.0F;
        return Math.round(c.slot().base * material(stack).quality * 10.0F) / 10.0F;
    }

    public static List<ItemStack> get(Player p) {
        List<ItemStack> stored = p.getData(ModAttachments.CLOTHING);
        List<ItemStack> out = new ArrayList<>(Slot.values().length);
        for (int i = 0; i < Slot.values().length; i++) out.add(i < stored.size() ? stored.get(i) : ItemStack.EMPTY);
        return out;
    }

    public static void set(Player p, List<ItemStack> items) {
        p.setData(ModAttachments.CLOTHING, new ArrayList<>(items));
    }

    public static float totalWarmth(Player p) {
        float sum = 0.0F;
        for (ItemStack s : get(p)) sum += warmth(s);
        return sum;
    }

    /** Надеть (из руки). @return то, что было в слоте. */
    public static ItemStack equip(Player p, ItemStack stack) {
        if (!(stack.getItem() instanceof ClothingItem c)) return stack;
        List<ItemStack> list = get(p);
        ItemStack old = list.get(c.slot().ordinal());
        list.set(c.slot().ordinal(), stack.copyWithCount(1));
        set(p, list);
        return old;
    }

    public static NonNullList<ItemStack> takeAll(Player p) {
        NonNullList<ItemStack> out = NonNullList.create();
        for (ItemStack s : get(p)) if (!s.isEmpty()) out.add(s);
        List<ItemStack> empty = new ArrayList<>();
        for (int i = 0; i < Slot.values().length; i++) empty.add(ItemStack.EMPTY);
        set(p, empty);
        return out;
    }

    private Clothing() {}
}
