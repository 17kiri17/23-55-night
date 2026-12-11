package net.harshwinter.survival;

import net.harshwinter.registry.ModAttachments;
import net.harshwinter.registry.ModEffects;
import net.harshwinter.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * Жажда: запас воды 0..20. Убывает со временем, быстрее при беге, в жаре и при расстройстве.
 * Сырая вода (обычная бутылка) утоляет жажду, но может вызвать расстройство — воду нужно кипятить.
 */
public final class Thirst {
    public static final float MAX = 20.0F;

    public static float get(ServerPlayer p) {
        return p.getData(ModAttachments.THIRST);
    }

    public static void add(ServerPlayer p, float amount) {
        p.setData(ModAttachments.THIRST, Mth.clamp(get(p) + amount, 0.0F, MAX));
    }

    /** Раз в секунду. */
    public static void tick(ServerPlayer p, float feelsLike) {
        if (p.isCreative() || p.isSpectator()) {
            p.setData(ModAttachments.THIRST, MAX);
            return;
        }
        float drain = 0.012F;
        if (p.isSprinting()) drain *= 1.8F;
        if (feelsLike > 25.0F) drain *= 1.5F;
        if (p.level().dimensionType().ultraWarm()) drain *= 2.0F;
        if (p.hasEffect(ModEffects.DYSENTERY)) drain *= 3.0F;
        float before = get(p);
        float now = Math.max(0.0F, before - drain);
        p.setData(ModAttachments.THIRST, now);

        if (now <= 0.0F) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0, true, false, true));
            if (p.tickCount % 80 < 20) p.hurt(p.damageSources().starve(), 1.0F);
        }
        if (before >= 6.0F && now < 6.0F) {
            p.displayClientMessage(Component.translatable("message.harshwinter.thirsty").withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** Сколько воды даёт выпитый/съеденный предмет. */
    public static float waterValue(ItemStack stack) {
        if (stack.is(Items.POTION)) {
            PotionContents c = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            return c.is(Potions.WATER) ? 5.0F : 2.0F;
        }
        if (stack.is(ModItems.BOILED_WATER.get())) return 8.0F;
        if (stack.is(ModItems.HOT_TEA.get()) || stack.is(ModItems.HERBAL_TEA.get())) return 6.0F;
        if (stack.is(ModItems.HOT_COCOA.get())) return 5.0F;
        if (stack.is(Items.MILK_BUCKET)) return 5.0F;
        if (stack.is(Items.HONEY_BOTTLE)) return 3.0F;
        if (stack.is(Items.MUSHROOM_STEW) || stack.is(Items.RABBIT_STEW) || stack.is(Items.BEETROOT_SOUP)
                || stack.is(Items.SUSPICIOUS_STEW)) return 3.0F;
        if (stack.is(ModItems.VEGETABLE_SOUP.get()) || stack.is(ModItems.MEAT_STEW.get())
                || stack.is(ModItems.FISH_SOUP.get()) || stack.is(ModItems.PORRIDGE.get())) return 4.0F;
        if (stack.is(Items.MELON_SLICE)) return 2.0F;
        if (stack.is(Items.SWEET_BERRIES) || stack.is(Items.GLOW_BERRIES) || stack.is(Items.APPLE)) return 1.0F;
        return 0.0F;
    }

    /** Вызвать после того, как игрок что-то съел или выпил. */
    public static void onConsumed(ServerPlayer p, ItemStack stack) {
        float w = waterValue(stack);
        if (w > 0) add(p, w);
        // Сырая вода: шанс расстройства
        if (stack.is(Items.POTION)
                && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)
                && p.getRandom().nextFloat() < 0.35F) {
            p.addEffect(new MobEffectInstance(ModEffects.DYSENTERY, 20 * 90, 0));
            p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20 * 30, 0));
            p.displayClientMessage(Component.translatable("message.harshwinter.dirty_water")
                    .withStyle(ChatFormatting.DARK_GREEN), true);
        }
    }

    private Thirst() {}
}
