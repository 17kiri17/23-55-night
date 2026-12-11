package net.harshwinter.survival;

import net.harshwinter.HarshWinter;
import net.harshwinter.registry.ModAttachments;
import net.harshwinter.registry.ModEffects;
import net.harshwinter.registry.ModItems;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * Простуда, воспаление лёгких, обморожение и сон в холоде.
 * <ul>
 * <li>Переохлаждение копится, пока тело ниже 34.5° или ты мокрый на холоде. На 100 — простуда.
 *     Если простыть снова, пока уже болеешь, — воспаление лёгких.</li>
 * <li>Обморожение копится, пока тело ниже 31°: каждая единица — минус сердце максимального здоровья
 *     (до 6). Само проходит в тепле очень медленно, мазь лечит сразу.</li>
 * </ul>
 */
public final class Health {
    private static final ResourceLocation FROSTBITE_ID = HarshWinter.id("frostbite");
    public static final float MAX_FROSTBITE = 6.0F;
    public static final int COLD_DURATION = 20 * 60 * 15;

    /** Раз в секунду. */
    public static void tick(ServerPlayer p, float body, float feelsLike, boolean warmRoom) {
        if (p.isCreative() || p.isSpectator()) return;

        // --- переохлаждение → простуда
        float exposure = p.getData(ModAttachments.EXPOSURE);
        boolean wet = p.isInWaterOrRain();
        float gain = 0.0F;
        if (body < 34.5F) gain += 1.5F;
        if (wet && feelsLike < 10.0F) gain += 1.0F;
        if (p.hasEffect(ModEffects.WARMTH)) gain *= 0.5F;
        if (gain > 0) exposure += gain;
        else if (body >= 36.0F) exposure -= warmRoom ? 1.5F : 0.5F;
        exposure = Mth.clamp(exposure, 0.0F, 100.0F);
        if (exposure >= 100.0F) {
            catchCold(p);
            exposure = 0.0F;
        }
        p.setData(ModAttachments.EXPOSURE, exposure);

        // --- обморожение
        float fb = p.getData(ModAttachments.FROSTBITE);
        int before = (int) fb;
        if (body < 31.0F) fb += 1.0F / 60.0F;                                  // +1 в минуту
        else if (body >= 36.0F && !p.hasEffect(ModEffects.COMMON_COLD)) fb -= 1.0F / 600.0F; // −1 за 10 минут
        fb = Mth.clamp(fb, 0.0F, MAX_FROSTBITE);
        p.setData(ModAttachments.FROSTBITE, fb);
        if ((int) fb > before) {
            p.displayClientMessage(Component.translatable("message.harshwinter.frostbite").withStyle(ChatFormatting.RED), false);
        }
        if (p.tickCount % 100 == 0 || (int) fb != before) updateFrostbiteHealth(p);
    }

    public static void catchCold(ServerPlayer p) {
        MobEffectInstance cur = p.getEffect(ModEffects.COMMON_COLD);
        if (cur == null) {
            p.addEffect(new MobEffectInstance(ModEffects.COMMON_COLD, COLD_DURATION, 0));
            p.displayClientMessage(Component.translatable("message.harshwinter.caught_cold").withStyle(ChatFormatting.AQUA), false);
        } else if (cur.getAmplifier() == 0) {
            p.removeEffect(ModEffects.COMMON_COLD);
            p.addEffect(new MobEffectInstance(ModEffects.COMMON_COLD, COLD_DURATION, 1));
            p.displayClientMessage(Component.translatable("message.harshwinter.pneumonia").withStyle(ChatFormatting.RED), false);
        }
    }

    /** Травяной отвар: простуда проходит, воспаление лёгких ослабевает до простуды. */
    public static void cureCold(ServerPlayer p) {
        MobEffectInstance cur = p.getEffect(ModEffects.COMMON_COLD);
        p.setData(ModAttachments.EXPOSURE, 0.0F);
        if (cur == null) return;
        p.removeEffect(ModEffects.COMMON_COLD);
        if (cur.getAmplifier() >= 1) {
            p.addEffect(new MobEffectInstance(ModEffects.COMMON_COLD, 20 * 60 * 4, 0));
            p.displayClientMessage(Component.translatable("message.harshwinter.cold_better").withStyle(ChatFormatting.GREEN), true);
        } else {
            p.displayClientMessage(Component.translatable("message.harshwinter.cold_cured").withStyle(ChatFormatting.GREEN), true);
        }
    }

    /** Сократить оставшуюся болезнь в долю раз (мёд, сон в тепле). */
    public static void shortenCold(ServerPlayer p, float factor) {
        MobEffectInstance cur = p.getEffect(ModEffects.COMMON_COLD);
        if (cur == null) return;
        int left = Math.max(20, (int) (cur.getDuration() * factor));
        p.removeEffect(ModEffects.COMMON_COLD);
        p.addEffect(new MobEffectInstance(ModEffects.COMMON_COLD, left, cur.getAmplifier()));
    }

    /** Применить снижение максимального здоровья от обморожения. */
    public static void updateFrostbiteHealth(ServerPlayer p) {
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        int lost = (int) (float) p.getData(ModAttachments.FROSTBITE);
        AttributeModifier current = hp.getModifier(FROSTBITE_ID);
        double amount = -2.0 * lost;
        if (current != null && current.amount() == amount) return;
        hp.removeModifier(FROSTBITE_ID);
        if (lost > 0) hp.addTransientModifier(new AttributeModifier(FROSTBITE_ID, amount, AttributeModifier.Operation.ADD_VALUE));
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    // ---------------------------------------------------------------- сон

    public static boolean hasBlanket(ServerPlayer p) {
        for (ItemStack s : p.getInventory().items) if (s.is(ModItems.FUR_BLANKET.get())) return true;
        return p.getOffhandItem().is(ModItems.FUR_BLANKET.get());
    }

    /** Игрок проспал ночь. */
    public static void onSlept(ServerPlayer p) {
        TemperatureLogic.Snapshot s = TemperatureLogic.compute(p);
        float feels = s.feelsLike() + (hasBlanket(p) ? 12.0F : 0.0F);
        Thirst.add(p, -4.0F);
        float comfort = net.harshwinter.Config.COMFORT_TEMPERATURE.get().floatValue();
        if (feels < comfort - 4.0F) {
            float body = p.getData(ModAttachments.BODY_TEMP);
            p.setData(ModAttachments.BODY_TEMP, Math.max(TemperatureLogic.MIN_BODY_TEMP + 3.0F, body - 3.0F));
            p.setData(ModAttachments.EXPOSURE, Math.min(100.0F, p.getData(ModAttachments.EXPOSURE) + 45.0F));
            p.displayClientMessage(Component.translatable("message.harshwinter.slept_cold").withStyle(ChatFormatting.AQUA), false);
        } else if (feels >= comfort + 3.0F) {
            p.setData(ModAttachments.BODY_TEMP, TemperatureLogic.NORMAL_BODY_TEMP);
            p.setData(ModAttachments.EXPOSURE, 0.0F);
            p.setData(ModAttachments.FROSTBITE, Math.max(0.0F, p.getData(ModAttachments.FROSTBITE) - 0.5F));
            shortenCold(p, 0.5F);
            updateFrostbiteHealth(p);
            p.displayClientMessage(Component.translatable("message.harshwinter.slept_warm").withStyle(ChatFormatting.GOLD), false);
        }
    }

    private Health() {}
}
