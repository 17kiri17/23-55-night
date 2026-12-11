package net.harshwinter.registry;

import net.harshwinter.HarshWinter;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, HarshWinter.MODID);

    /** «Тепло внутри»: каждый уровень даёт +8 °C к ощущаемой температуре. */
    public static final DeferredHolder<MobEffect, MobEffect> WARMTH = EFFECTS.register("warmth",
            () -> new SimpleEffect(MobEffectCategory.BENEFICIAL, 0xFF8A2B));

    public static final float WARMTH_PER_LEVEL = 8.0F;

    /**
     * Простуда (уровень I) и воспаление лёгких (уровень II).
     * Слабость, медленнее ходишь, кашель и чихание тратят сытость, хуже согреваешься.
     * Воспаление лёгких ещё и отнимает здоровье (но не ниже 2 сердец).
     */
    public static final DeferredHolder<MobEffect, MobEffect> COMMON_COLD = EFFECTS.register("common_cold",
            () -> new ColdEffect(MobEffectCategory.HARMFUL, 0x9FC6D8)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, HarshWinter.id("common_cold_speed"),
                            -0.08, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.ATTACK_DAMAGE, HarshWinter.id("common_cold_attack"),
                            -1.0, AttributeModifier.Operation.ADD_VALUE));

    /** Расстройство от грязной воды: жажда растёт втрое быстрее, тратится сытость. */
    public static final DeferredHolder<MobEffect, MobEffect> DYSENTERY = EFFECTS.register("dysentery",
            () -> new DysenteryEffect(MobEffectCategory.HARMFUL, 0x7A6A2A));

    private static class SimpleEffect extends MobEffect {
        SimpleEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }

    private static class ColdEffect extends MobEffect {
        ColdEffect(MobEffectCategory category, int color) {
            super(category, color);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 120 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            if (entity.level().isClientSide) return true;
            entity.level().playSound(null, entity.blockPosition(), SoundEvents.PANDA_SNEEZE, SoundSource.PLAYERS,
                    0.6F, 0.7F + entity.getRandom().nextFloat() * 0.2F);
            if (entity instanceof Player p) p.causeFoodExhaustion(0.6F * (amplifier + 1));
            if (amplifier >= 1 && entity.getHealth() > 4.0F) {
                entity.hurt(entity.damageSources().magic(), 1.0F);
            }
            return true;
        }
    }

    private static class DysenteryEffect extends MobEffect {
        DysenteryEffect(MobEffectCategory category, int color) {
            super(category, color);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 60 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            if (entity instanceof Player p) p.causeFoodExhaustion(1.0F);
            return true;
        }
    }

    private ModEffects() {}
}
