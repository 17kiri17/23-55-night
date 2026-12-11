package net.harshwinter.blizzard;

import net.harshwinter.Config;
import net.harshwinter.network.BlizzardPayload;
import net.harshwinter.temperature.Seasons;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Снежные бури в Верхнем мире. Три уровня силы, зависят от сезона:
 * летом бурь нет, весной — только метели, осенью метели и бури, зимой бывает ледяной шторм.
 * Перед бурей приходит предупреждение. Ещё здесь сезонная погода: зимой замерзает вода
 * и ложится снег, весной и летом снег тает.
 */
public final class BlizzardManager {
    private static final int RAMP = 600; // 30 секунд на нарастание и стихание
    private static final int WARNING = 2400; // предупреждение за 2 минуты
    private static final int SNOW_RADIUS = 40;

    /** Данные на клиенте (приходят пакетом). */
    public static float clientIntensity = 0.0F;
    public static Severity clientSeverity = Severity.WEAK;

    private BlizzardManager() {}

    public static BlizzardData data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(BlizzardData.factory(), BlizzardData.NAME);
    }

    /** 0..1 — сила бури в этом мире. Работает и на клиенте, и на сервере. */
    public static float intensity(Level level) {
        if (level.dimension() != Level.OVERWORLD) return 0.0F;
        if (level.isClientSide) return clientIntensity;
        if (!(level instanceof ServerLevel server)) return 0.0F;
        return intensity(data(server));
    }

    public static Severity severity(Level level) {
        if (level.isClientSide) return clientSeverity;
        if (level instanceof ServerLevel server) return data(server.getServer().overworld()).severity();
        return Severity.WEAK;
    }

    private static float intensity(BlizzardData d) {
        if (d.remaining <= 0 || d.duration <= 0) return 0.0F;
        int elapsed = d.duration - d.remaining;
        float in = Mth.clamp(elapsed / (float) RAMP, 0.0F, 1.0F);
        float out = Mth.clamp(d.remaining / (float) RAMP, 0.0F, 1.0F);
        return Math.min(in, out);
    }

    // ---------------------------------------------------------------- тик

    /** Вызывается каждый тик Верхнего мира. */
    public static void tick(ServerLevel level) {
        BlizzardData d = data(level);
        RandomSource random = level.getRandom();
        float before = intensity(d);

        if (d.remaining > 0) {
            d.remaining--;
            if (d.remaining == 0) {
                d.cooldown = nextInterval(level, random);
                d.warned = false;
                broadcast(level, Component.translatable("message.harshwinter.blizzard_end").withStyle(ChatFormatting.GRAY));
            }
            d.setDirty();
        } else if (Config.BLIZZARDS.get()) {
            if (d.cooldown < 0) d.cooldown = nextInterval(level, random);
            d.cooldown--;
            if (d.cooldown == WARNING && !d.warned && Seasons.season(level) != Seasons.Season.SUMMER) {
                d.warned = true;
                broadcast(level, Component.translatable("message.harshwinter.blizzard_warning").withStyle(ChatFormatting.YELLOW));
            }
            if (d.cooldown <= 0) {
                Severity s = rollSeverity(level, random);
                if (s == null) {
                    d.cooldown = 6000 + random.nextInt(6000); // летом бурь нет — проверим позже
                    d.warned = false;
                } else {
                    int base = randomBetween(random, Config.BLIZZARD_MIN_DURATION.get(), Config.BLIZZARD_MAX_DURATION.get());
                    start(level, s, Math.round(base * s.duration));
                }
            }
            d.setDirty();
        }

        float now = intensity(d);
        if ((Math.abs(now - before) > 0.0001F && level.getGameTime() % 10 == 0) || (before > 0) != (now > 0)) {
            sync(level, now, d.severity());
        }

        if (now > 0.0F) {
            Severity s = d.severity();
            if (Config.SNOW_ACCUMULATION.get()) accumulateSnow(level, now, s);
            if (level.getGameTime() % 20 == 0) affectPlayers(level, now, s);
        }

        if (Config.SNOW_ACCUMULATION.get() && Config.SEASONS.get()) seasonalWeather(level);
    }

    private static void affectPlayers(ServerLevel level, float intensity, Severity s) {
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator()) continue;
            boolean exposed = level.canSeeSky(p.blockPosition().above());
            if (!exposed) continue;
            if (level.getBiome(p.blockPosition()).value().getBaseTemperature() >= 1.0F) continue;
            // Ветер ледяного шторма сам по себе сбивает шаг
            if (s == Severity.EXTREME && intensity > 0.4F) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, true, false, true));
            }
            if (level.getGameTime() % 80 == 0) {
                float vol = (s == Severity.WEAK ? 0.15F : s == Severity.STRONG ? 0.3F : 0.5F) * intensity;
                level.playSound(null, p.blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, vol, 0.6F);
            }
        }
    }

    private static Severity rollSeverity(ServerLevel level, RandomSource r) {
        float x = r.nextFloat();
        return switch (Seasons.season(level)) {
            case SUMMER -> null;
            case SPRING -> Severity.WEAK;
            case AUTUMN -> x < 0.7F ? Severity.WEAK : Severity.STRONG;
            case WINTER -> x < 0.3F ? Severity.WEAK : x < 0.75F ? Severity.STRONG : Severity.EXTREME;
        };
    }

    private static int nextInterval(ServerLevel level, RandomSource r) {
        int t = randomBetween(r, Config.BLIZZARD_MIN_INTERVAL.get(), Config.BLIZZARD_MAX_INTERVAL.get());
        if (Seasons.season(level) == Seasons.Season.WINTER) t /= 2; // зимой бури чаще
        return Math.max(t, WARNING + 200);
    }

    public static void start(ServerLevel level, Severity severity, int durationTicks) {
        BlizzardData d = data(level);
        d.duration = Math.max(durationTicks, RAMP * 2 + 20);
        d.remaining = d.duration;
        d.severity = severity.ordinal();
        d.warned = false;
        d.setDirty();
        broadcast(level, Component.translatable("message.harshwinter.blizzard_start." + severity.key)
                .withStyle(severity.color));
        sync(level, intensity(d), severity);
    }

    public static void stop(ServerLevel level) {
        BlizzardData d = data(level);
        if (d.remaining > RAMP) d.remaining = RAMP; // плавно стихнет за 30 секунд
        d.setDirty();
    }

    public static void sync(ServerLevel level, float intensity, Severity severity) {
        net.harshwinter.network.ModNetwork.sendToDimension(level, new BlizzardPayload(intensity, (byte) severity.ordinal()));
    }

    public static void syncTo(ServerPlayer player) {
        Level level = player.level();
        net.harshwinter.network.ModNetwork.send(player,
                new BlizzardPayload(intensity(level), (byte) severity(level).ordinal()));
    }

    private static void broadcast(ServerLevel level, Component msg) {
        for (ServerPlayer p : level.players()) p.displayClientMessage(msg, false);
    }

    private static int randomBetween(RandomSource r, int a, int b) {
        int lo = Math.min(a, b), hi = Math.max(a, b);
        return lo + r.nextInt(hi - lo + 1);
    }

    // ---------------------------------------------------------------- барометр

    /** Прогноз для барометра. */
    public static Component forecast(ServerLevel overworld) {
        BlizzardData d = data(overworld);
        if (intensity(d) > 0.0F || d.remaining > 0) {
            int min = Math.max(1, d.remaining / 1200);
            return Component.translatable("message.harshwinter.barometer_now",
                    Component.translatable(d.severity().translationKey()), min).withStyle(d.severity().color);
        }
        if (!Config.BLIZZARDS.get()) {
            return Component.translatable("message.harshwinter.barometer_clear").withStyle(ChatFormatting.GREEN);
        }
        Seasons.Season season = Seasons.season(overworld);
        if (season == Seasons.Season.SUMMER) {
            return Component.translatable("message.harshwinter.barometer_summer").withStyle(ChatFormatting.GREEN);
        }
        int t = Math.max(0, d.cooldown);
        if (t <= 2400) return Component.translatable("message.harshwinter.barometer_soon").withStyle(ChatFormatting.RED);
        if (t <= 12000) return Component.translatable("message.harshwinter.barometer_falling").withStyle(ChatFormatting.GOLD);
        if (t <= 24000) return Component.translatable("message.harshwinter.barometer_day").withStyle(ChatFormatting.YELLOW);
        return Component.translatable("message.harshwinter.barometer_clear").withStyle(ChatFormatting.GREEN);
    }

    // ---------------------------------------------------------------- снег

    private static boolean warmBiome(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).value().getBaseTemperature() >= 1.0F;
    }

    private static BlockPos randomTop(ServerLevel level, BlockPos center, RandomSource r) {
        int x = center.getX() + r.nextInt(SNOW_RADIUS * 2 + 1) - SNOW_RADIUS;
        int z = center.getZ() + r.nextInt(SNOW_RADIUS * 2 + 1) - SNOW_RADIUS;
        BlockPos column = new BlockPos(x, 0, z);
        if (!level.hasChunkAt(column)) return null;
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
    }

    private static void accumulateSnow(ServerLevel level, float intensity, Severity s) {
        int attempts = Math.round(s.snowRate * intensity * Config.SNOW_AMOUNT.get().floatValue());
        RandomSource r = level.getRandom();
        for (ServerPlayer player : level.players()) {
            for (int i = 0; i < attempts; i++) {
                BlockPos top = randomTop(level, player.blockPosition(), r);
                if (top != null) addSnow(level, top, s.maxSnow, r);
            }
        }
    }

    /** Добавить слой снега в колонне. maxSnow — максимальная высота в слоях (до 16 = 2 блока). */
    private static void addSnow(ServerLevel level, BlockPos top, int maxSnow, RandomSource r) {
        if (warmBiome(level, top)) return;
        if (level.getBrightness(LightLayer.BLOCK, top) > 11) return; // у огня и факелов снег тает

        BlockState below = level.getBlockState(top.below());
        if (below.is(Blocks.WATER) && below.getFluidState().is(Fluids.WATER) && below.getFluidState().isSource()) {
            if (r.nextInt(3) == 0) level.setBlock(top.below(), Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL);
            return;
        }

        BlockState state = level.getBlockState(top);
        BlockPos target = null;
        if (state.is(Blocks.SNOW)) target = top;
        else if (below.is(Blocks.SNOW)) target = top.below();

        if (target != null) {
            BlockState snow = level.getBlockState(target);
            int layers = snow.getValue(SnowLayerBlock.LAYERS);
            boolean onDrift = level.getBlockState(target.below()).is(Blocks.SNOW_BLOCK);
            int height = layers + (onDrift ? 8 : 0);
            if (height >= maxSnow) return;
            if (layers < 8) {
                level.setBlock(target, snow.setValue(SnowLayerBlock.LAYERS, layers + 1), Block.UPDATE_CLIENTS);
            } else if (!onDrift && level.getBlockState(target.above()).isAir()) {
                // целый блок снега превращается в сугроб, сверху начинает расти следующий
                level.setBlock(target, Blocks.SNOW_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(target.above(), Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            return;
        }

        if (state.isAir()) {
            BlockState snow = Blocks.SNOW.defaultBlockState();
            if (snow.canSurvive(level, top)) level.setBlock(top, snow, Block.UPDATE_CLIENTS);
        }
    }

    /** Сезонная погода вокруг игроков: зимой мороз, весной и летом оттепель. */
    private static void seasonalWeather(ServerLevel level) {
        Seasons.Season season = Seasons.season(level);
        RandomSource r = level.getRandom();
        for (ServerPlayer player : level.players()) {
            for (int i = 0; i < 3; i++) {
                BlockPos top = randomTop(level, player.blockPosition(), r);
                if (top == null) continue;
                float biome = level.getBiome(top).value().getBaseTemperature();
                switch (season) {
                    case WINTER -> {
                        // замерзает вода, в снегопад ложится тонкий снег даже на равнинах
                        if (level.isRaining() && intensity(level) <= 0.0F && r.nextInt(4) == 0) {
                            addSnow(level, top, 3, r);
                        } else if (biome < 0.9F && r.nextInt(6) == 0) {
                            BlockState below = level.getBlockState(top.below());
                            if (below.is(Blocks.WATER) && below.getFluidState().isSource()) {
                                level.setBlock(top.below(), Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL);
                            }
                        }
                    }
                    case SPRING, SUMMER -> {
                        if (intensity(level) > 0.0F) continue;
                        // в вечных снегах тает только летом
                        if (biome < 0.15F && season == Seasons.Season.SPRING) continue;
                        if (biome < -0.3F) continue;
                        melt(level, top, season == Seasons.Season.SUMMER ? 1 : 3, r);
                    }
                    default -> {}
                }
            }
        }
    }

    private static void melt(ServerLevel level, BlockPos top, int chance, RandomSource r) {
        if (r.nextInt(chance) != 0) return;
        BlockPos target = null;
        if (level.getBlockState(top).is(Blocks.SNOW)) target = top;
        else if (level.getBlockState(top.below()).is(Blocks.SNOW)) target = top.below();
        if (target != null) {
            BlockState snow = level.getBlockState(target);
            int layers = snow.getValue(SnowLayerBlock.LAYERS);
            if (layers <= 1) level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            else level.setBlock(target, snow.setValue(SnowLayerBlock.LAYERS, layers - 1), Block.UPDATE_CLIENTS);
            return;
        }
        BlockState below = level.getBlockState(top.below());
        if (below.is(Blocks.ICE) && r.nextInt(4) == 0) {
            level.setBlock(top.below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
