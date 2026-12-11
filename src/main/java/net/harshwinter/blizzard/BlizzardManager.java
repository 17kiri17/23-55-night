package net.harshwinter.blizzard;

import net.harshwinter.Config;
import net.harshwinter.network.BlizzardPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.LightLayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Снежные бури в Верхнем мире: периодически начинаются, плавно нарастают и стихают,
 * сильно охлаждают всех под открытым небом и засыпают мир снегом.
 */
public final class BlizzardManager {
    private static final int RAMP = 600; // 30 секунд на нарастание и стихание
    private static final int SNOW_RADIUS = 40;

    /** Интенсивность на клиенте (приходит пакетом). */
    public static float clientIntensity = 0.0F;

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

    private static float intensity(BlizzardData d) {
        if (d.remaining <= 0 || d.duration <= 0) return 0.0F;
        int elapsed = d.duration - d.remaining;
        float in = Mth.clamp(elapsed / (float) RAMP, 0.0F, 1.0F);
        float out = Mth.clamp(d.remaining / (float) RAMP, 0.0F, 1.0F);
        return Math.min(in, out);
    }

    /** Вызывается каждый тик Верхнего мира. */
    public static void tick(ServerLevel level) {
        BlizzardData d = data(level);
        RandomSource random = level.getRandom();
        float before = intensity(d);

        if (d.remaining > 0) {
            d.remaining--;
            if (d.remaining == 0) {
                d.cooldown = randomBetween(random, Config.BLIZZARD_MIN_INTERVAL.get(), Config.BLIZZARD_MAX_INTERVAL.get());
                broadcast(level, "message.harshwinter.blizzard_end", ChatFormatting.GRAY);
            }
            d.setDirty();
        } else if (Config.BLIZZARDS.get()) {
            if (d.cooldown < 0) {
                d.cooldown = randomBetween(random, Config.BLIZZARD_MIN_INTERVAL.get(), Config.BLIZZARD_MAX_INTERVAL.get());
            }
            if (--d.cooldown <= 0) {
                start(level, randomBetween(random, Config.BLIZZARD_MIN_DURATION.get(), Config.BLIZZARD_MAX_DURATION.get()));
            }
            d.setDirty();
        }

        float now = intensity(d);
        if (Math.abs(now - before) > 0.0001F && level.getGameTime() % 10 == 0 || (before > 0) != (now > 0)) {
            sync(level, now);
        }

        if (now > 0.0F) {
            if (Config.SNOW_ACCUMULATION.get()) accumulateSnow(level, now);
            if (level.getGameTime() % 80 == 0) {
                for (ServerPlayer p : level.players()) {
                    if (level.canSeeSky(p.blockPosition().above())) {
                        level.playSound(null, p.blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER,
                                0.25F * now, 0.6F);
                    }
                }
            }
        }
    }

    public static void start(ServerLevel level, int durationTicks) {
        BlizzardData d = data(level);
        d.duration = Math.max(durationTicks, RAMP * 2 + 20);
        d.remaining = d.duration;
        d.setDirty();
        broadcast(level, "message.harshwinter.blizzard_start", ChatFormatting.AQUA);
        sync(level, intensity(d));
    }

    public static void stop(ServerLevel level) {
        BlizzardData d = data(level);
        if (d.remaining > RAMP) d.remaining = RAMP; // плавно стихнет за 30 секунд
        d.setDirty();
    }

    public static void sync(ServerLevel level, float intensity) {
        PacketDistributor.sendToPlayersInDimension(level, new BlizzardPayload(intensity));
    }

    public static void syncTo(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new BlizzardPayload(intensity(player.level())));
    }

    private static void broadcast(ServerLevel level, String key, ChatFormatting color) {
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(Component.translatable(key).withStyle(color), false);
        }
    }

    private static int randomBetween(RandomSource r, int a, int b) {
        int lo = Math.min(a, b), hi = Math.max(a, b);
        return lo + r.nextInt(hi - lo + 1);
    }

    // ---------------------------------------------------------------- снег

    private static void accumulateSnow(ServerLevel level, float intensity) {
        int attempts = Math.round(Config.SNOW_PLACEMENTS_PER_TICK.get() * intensity);
        int maxLayers = Config.MAX_SNOW_LAYERS.get();
        RandomSource r = level.getRandom();
        for (ServerPlayer player : level.players()) {
            BlockPos center = player.blockPosition();
            for (int i = 0; i < attempts; i++) {
                int x = center.getX() + r.nextInt(SNOW_RADIUS * 2 + 1) - SNOW_RADIUS;
                int z = center.getZ() + r.nextInt(SNOW_RADIUS * 2 + 1) - SNOW_RADIUS;
                BlockPos column = new BlockPos(x, 0, z);
                if (!level.hasChunkAt(column)) continue;
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
                snowAt(level, top, maxLayers, r);
            }
        }
    }

    private static void snowAt(ServerLevel level, BlockPos top, int maxLayers, RandomSource r) {
        // В жарких биомах (пустыня, саванна, бесплодные земли) снег не ложится
        if (level.getBiome(top).value().getBaseTemperature() >= 1.0F) return;
        // Рядом с ярким светом (факелы, костры) снег тает
        if (level.getBrightness(LightLayer.BLOCK, top) > 11) return;

        BlockState below = level.getBlockState(top.below());

        // Замерзание воды
        if (below.getFluidState().is(Fluids.WATER) && below.getFluidState().isSource()
                && below.is(Blocks.WATER)) {
            if (r.nextInt(3) == 0) level.setBlockAndUpdate(top.below(), Blocks.ICE.defaultBlockState());
            return;
        }

        // Наращивание существующего сугроба
        BlockPos target = null;
        BlockState state = level.getBlockState(top);
        if (state.is(Blocks.SNOW)) target = top;
        else if (below.is(Blocks.SNOW)) target = top.below();
        if (target != null) {
            BlockState snow = level.getBlockState(target);
            int layers = snow.getValue(SnowLayerBlock.LAYERS);
            if (layers < maxLayers) {
                level.setBlockAndUpdate(target, snow.setValue(SnowLayerBlock.LAYERS, layers + 1));
            }
            return;
        }

        // Новый слой снега
        if (state.isAir()) {
            BlockState snow = Blocks.SNOW.defaultBlockState();
            if (snow.canSurvive(level, top)) {
                level.setBlockAndUpdate(top, snow);
            }
        }
    }
}
