package net.harshwinter.registry;

import net.harshwinter.HarshWinter;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, HarshWinter.MODID);

    /** «Тепло внутри»: каждый уровень даёт +8 °C к ощущаемой температуре. */
    public static final DeferredHolder<MobEffect, MobEffect> WARMTH = EFFECTS.register("warmth",
            () -> new WarmthEffect(MobEffectCategory.BENEFICIAL, 0xFF8A2B));

    public static final float WARMTH_PER_LEVEL = 8.0F;

    private static class WarmthEffect extends MobEffect {
        WarmthEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }

    private ModEffects() {}
}
