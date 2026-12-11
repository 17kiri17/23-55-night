package net.harshwinter.temperature;

import net.harshwinter.registry.ModArmorMaterials;
import net.harshwinter.registry.ModDataComponents;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Тепло одежды и брони (°C к ощущаемой температуре).
 * Сама по себе броня греет слабо (металл — холодный), но любую часть можно утеплить на верстаке:
 * часть брони + шерсть = шерстяная подкладка (+10 за комплект), + мех = меховая подкладка (+18 за комплект).
 */
public final class ArmorWarmth {
    public static final int LINING_NONE = 0;
    public static final int LINING_WOOL = 1;
    public static final int LINING_FUR = 2;

    /** Базовое тепло полного комплекта. */
    private static float setWarmth(Holder<ArmorMaterial> material) {
        if (material.is(ModArmorMaterials.FUR.getKey())) return 22.0F;
        if (same(material, ArmorMaterials.LEATHER)) return 6.0F;
        if (same(material, ArmorMaterials.NETHERITE)) return 3.0F;
        if (same(material, ArmorMaterials.DIAMOND)) return 2.0F;
        if (same(material, ArmorMaterials.IRON)) return 2.0F;
        if (same(material, ArmorMaterials.GOLD)) return 2.0F;
        if (same(material, ArmorMaterials.TURTLE)) return 2.0F;
        if (same(material, ArmorMaterials.CHAIN)) return 1.0F;
        return 2.0F; // броня из других модов
    }

    /** Тепло подкладки за полный комплект. */
    public static float liningSetWarmth(int lining) {
        return switch (lining) {
            case LINING_WOOL -> 10.0F;
            case LINING_FUR -> 18.0F;
            default -> 0.0F;
        };
    }

    private static boolean same(Holder<ArmorMaterial> a, Holder<ArmorMaterial> b) {
        return b.unwrapKey().map(key -> a.is(key)).orElse(false);
    }

    /** Доля комплекта, которую даёт каждая часть. */
    public static float share(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> 0.20F;
            case CHESTPLATE -> 0.35F;
            case LEGGINGS -> 0.30F;
            case BOOTS -> 0.15F;
            case BODY -> 0.0F;
        };
    }

    /** Сколько единиц материала нужно на подкладку этой части. */
    public static int liningCost(ArmorItem.Type type) {
        return switch (type) {
            case HELMET, BOOTS -> 2;
            case CHESTPLATE -> 4;
            case LEGGINGS -> 3;
            case BODY -> 99;
        };
    }

    public static int lining(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.LINING.get(), LINING_NONE);
    }

    public static float base(ItemStack stack) {
        if (stack.isEmpty()) return 0.0F;
        if (stack.getItem() instanceof ArmorItem armor) {
            return round(setWarmth(armor.getMaterial()) * share(armor.getType()));
        }
        if (stack.is(Items.ELYTRA)) return 0.5F;
        if (stack.is(Items.CARVED_PUMPKIN)) return 1.0F;
        return 0.0F;
    }

    public static float liningBonus(ItemStack stack) {
        if (stack.getItem() instanceof ArmorItem armor) {
            return round(liningSetWarmth(lining(stack)) * share(armor.getType()));
        }
        return 0.0F;
    }

    public static float of(ItemStack stack) {
        return base(stack) + liningBonus(stack);
    }

    public static float total(Player player) {
        float sum = 0.0F;
        for (EquipmentSlot slot : new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            sum += of(player.getItemBySlot(slot));
        }
        return sum + net.harshwinter.survival.Clothing.totalWarmth(player);
    }

    private static float round(float v) {
        return Math.round(v * 10.0F) / 10.0F;
    }

    private ArmorWarmth() {}
}
