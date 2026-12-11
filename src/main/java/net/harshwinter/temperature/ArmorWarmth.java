package net.harshwinter.temperature;

import net.harshwinter.registry.ModArmorMaterials;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Показатель тепла у одежды и брони. Значение — сколько °C добавляет предмет к ощущаемой температуре.
 * Полный комплект: мех 24, кожа 14, незерит 8, алмаз 6, железо/золото 4, кольчуга 3.
 */
public final class ArmorWarmth {

    /** Тепло полного комплекта из материала. */
    private static float setWarmth(Holder<ArmorMaterial> material) {
        if (material.is(ModArmorMaterials.FUR.getKey())) return 24.0F;
        if (same(material, ArmorMaterials.LEATHER)) return 14.0F;
        if (same(material, ArmorMaterials.NETHERITE)) return 8.0F;
        if (same(material, ArmorMaterials.DIAMOND)) return 6.0F;
        if (same(material, ArmorMaterials.IRON)) return 4.0F;
        if (same(material, ArmorMaterials.GOLD)) return 4.0F;
        if (same(material, ArmorMaterials.TURTLE)) return 5.0F;
        if (same(material, ArmorMaterials.CHAIN)) return 3.0F;
        return 4.0F; // броня из других модов
    }

    private static boolean same(Holder<ArmorMaterial> a, Holder<ArmorMaterial> b) {
        return b.unwrapKey().map(key -> a.is(key)).orElse(false);
    }

    /** Доля комплекта, которую даёт каждая часть. */
    private static float share(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> 0.20F;
            case CHESTPLATE -> 0.35F;
            case LEGGINGS -> 0.30F;
            case BOOTS -> 0.15F;
            case BODY -> 0.0F;
        };
    }

    public static float of(ItemStack stack) {
        if (stack.isEmpty()) return 0.0F;
        if (stack.getItem() instanceof ArmorItem armor) {
            return Math.round(setWarmth(armor.getMaterial()) * share(armor.getType()) * 10.0F) / 10.0F;
        }
        if (stack.is(Items.ELYTRA)) return 1.0F;
        if (stack.is(Items.CARVED_PUMPKIN)) return 1.0F;
        return 0.0F;
    }

    public static float total(Player player) {
        float sum = 0.0F;
        for (EquipmentSlot slot : new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            sum += of(player.getItemBySlot(slot));
        }
        return sum;
    }

    private ArmorWarmth() {}
}
