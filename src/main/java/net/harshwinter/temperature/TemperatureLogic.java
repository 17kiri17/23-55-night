package net.harshwinter.temperature;

import net.harshwinter.Config;
import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.item.HotWaterBottleItem;
import net.harshwinter.network.TemperaturePayload;
import net.harshwinter.registry.ModAttachments;
import net.harshwinter.registry.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Вся математика температуры. Вызывается раз в секунду для каждого игрока на сервере.
 *
 * <pre>
 * Температура среды  = биом + высота + время суток + погода + буря (+ укрытие, пещеры)
 * Ощущается как      = среда + тепло одежды + костры/печки рядом + горячие напитки + грелка
 * Температура тела   стремится вниз, если «ощущается» ниже комфортной, и восстанавливается до 36.6, если выше.
 * </pre>
 */
public final class TemperatureLogic {
    public static final float NORMAL_BODY_TEMP = 36.6F;
    public static final float MIN_BODY_TEMP = 28.0F;

    /** Пороги переохлаждения. */
    public static final float CHILLED = 35.5F;
    public static final float COLD = 34.0F;
    public static final float FREEZING = 32.5F;

    public record Snapshot(float ambient, float feelsLike, float body, Shelter.Result shelter,
                           float armor, float heat, float drinks, float bottle) {}

    // ---------------------------------------------------------------- среда

    /** Температура среды в точке, без учёта самого игрока. */
    public static float ambient(Level level, BlockPos head, Shelter.Result shelter) {
        float offset = Config.TEMPERATURE_OFFSET.get().floatValue();

        if (level.dimensionType().ultraWarm()) return 38.0F + offset; // Незер
        if (level.dimension() == Level.END) return -18.0F + offset;

        Biome biome = level.getBiome(head).value();
        // Ванильная «температура» биома: заснеженные ≈ 0, равнины 0.8, пустыня 2.0.
        float t = biome.getBaseTemperature() * 25.0F - 12.0F + offset;

        // Высоко в горах холоднее
        if (head.getY() > 80) t -= (head.getY() - 80) / 12.0F;

        boolean exposed = level.canSeeSky(head);
        float q = shelter.quality();
        float exposure = 0.0F; // всё, что зависит от неба и ветра

        if (exposed) {
            if (!level.isDay()) exposure -= 6.0F;
            else if (!level.isRaining()) t += 3.0F; // солнце пригревает
            if (level.isRaining()) {
                exposure -= biome.coldEnoughToSnow(head) ? 3.0F : 4.0F;
            }
        }

        float blizzard = BlizzardManager.intensity(level);
        if (blizzard > 0.0F && biome.getBaseTemperature() < 1.0F) {
            // Под открытым небом — полный удар, в помещении холод всё равно немного просачивается
            exposure -= (exposed ? 14.0F : 5.0F) * blizzard;
        }

        t += exposure * (1.0F - q);

        // Укрытие само по себе сохраняет тепло
        t += 12.0F * q;

        // Глубоко под землёй температура стабильная, около +10
        int sea = level.getSeaLevel();
        if (!exposed && head.getY() < sea - 8) {
            float depth = Mth.clamp((sea - 8 - head.getY()) / 32.0F, 0.0F, 1.0F);
            t = Mth.lerp(depth, t, Math.max(t, 10.0F));
        }
        return t;
    }

    // ---------------------------------------------------------------- игрок

    public static Snapshot compute(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos head = player.blockPosition().above();

        Shelter.Result shelter = Shelter.evaluate(level, player);
        float ambient = ambient(level, head, shelter);

        float armor = ArmorWarmth.total(player);

        // В закрытом помещении тепло от огня держится лучше
        float heat = HeatSources.heatAround(level, player) * (1.0F + 0.8F * shelter.quality())
                + HeatSources.heldItemHeat(player);

        float drinks = 0.0F;
        MobEffectInstance warmth = player.getEffect(ModEffects.WARMTH);
        if (warmth != null) drinks = ModEffects.WARMTH_PER_LEVEL * (warmth.getAmplifier() + 1);

        float bottle = findHotBottle(player).isEmpty() ? 0.0F : HotWaterBottleItem.WARMTH;

        float wet = 0.0F;
        if (player.isInWater()) wet = -10.0F;
        else if (player.isInWaterOrRain()) wet = -2.0F;

        float feels = ambient + armor + heat + drinks + bottle + wet;
        float body = player.getData(ModAttachments.BODY_TEMP);
        return new Snapshot(ambient, feels, body, shelter, armor, heat, drinks, bottle);
    }

    /** Раз в секунду: пересчитать, обновить тело, наложить эффекты, отправить данные клиенту. */
    public static void update(ServerPlayer player) {
        Snapshot s = compute(player);
        float body = s.body();
        float prev = body;

        if (player.isCreative() || player.isSpectator()) {
            body = NORMAL_BODY_TEMP;
        } else {
            float comfort = Config.COMFORT_TEMPERATURE.get().floatValue();
            if (s.feelsLike() < comfort) {
                float rate = (comfort - s.feelsLike()) * 0.002F * Config.COLD_SPEED.get().floatValue();
                body -= Math.min(rate, 0.25F);
            } else if (body < NORMAL_BODY_TEMP) {
                float rate = 0.05F + (s.feelsLike() - comfort) * 0.01F;
                body += Math.min(rate, 0.6F) * Config.WARM_SPEED.get().floatValue();
                body = Math.min(body, NORMAL_BODY_TEMP);
            }
            body = Mth.clamp(body, MIN_BODY_TEMP, NORMAL_BODY_TEMP);
            tickHotBottle(player);
            applyEffects(player, body, prev);
        }

        player.setData(ModAttachments.BODY_TEMP, body);
        PacketDistributor.sendToPlayer(player, new TemperaturePayload(
                body, s.ambient(), s.feelsLike(), s.shelter().quality(),
                (byte) s.shelter().material().ordinal(), s.armor()));
    }

    private static void applyEffects(ServerPlayer player, float body, float prev) {
        if (body < CHILLED) {
            int slow = body < FREEZING ? 2 : body < COLD ? 1 : 0;
            add(player, MobEffects.MOVEMENT_SLOWDOWN, slow);
        }
        if (body < COLD) {
            add(player, MobEffects.DIG_SLOWDOWN, body < FREEZING ? 1 : 0);
        }
        if (body < FREEZING) {
            add(player, MobEffects.WEAKNESS, 0);
            if (Config.FREEZE_DAMAGE.get() && player.tickCount % 40 < 20) {
                float dmg = body < 30.5F ? 2.0F : 1.0F;
                player.hurt(player.damageSources().freeze(), dmg);
            }
        }

        // Сообщения при пересечении порогов (только когда становится хуже)
        if (prev >= CHILLED && body < CHILLED) {
            message(player, "message.harshwinter.chilled", ChatFormatting.AQUA);
        } else if (prev >= COLD && body < COLD) {
            message(player, "message.harshwinter.cold", ChatFormatting.BLUE);
        } else if (prev >= FREEZING && body < FREEZING) {
            message(player, "message.harshwinter.freezing", ChatFormatting.DARK_AQUA);
        }
    }

    private static void add(ServerPlayer player, Holder<MobEffect> effect, int amplifier) {
        // ambient = true, без частиц, но со значком
        player.addEffect(new MobEffectInstance(effect, 50, amplifier, true, false, true));
    }

    private static void message(ServerPlayer player, String key, ChatFormatting color) {
        player.displayClientMessage(Component.translatable(key).withStyle(color), true);
    }

    // ---------------------------------------------------------------- грелка

    public static ItemStack findHotBottle(ServerPlayer player) {
        Inventory inv = player.getInventory();
        for (ItemStack stack : inv.offhand) {
            if (HotWaterBottleItem.isHot(stack)) return stack;
        }
        for (ItemStack stack : inv.items) {
            if (HotWaterBottleItem.isHot(stack)) return stack;
        }
        return ItemStack.EMPTY;
    }

    private static void tickHotBottle(ServerPlayer player) {
        ItemStack bottle = findHotBottle(player);
        if (!bottle.isEmpty()) {
            HotWaterBottleItem.setHeat(bottle, HotWaterBottleItem.getHeat(bottle) - 1);
        }
    }

    private TemperatureLogic() {}
}
