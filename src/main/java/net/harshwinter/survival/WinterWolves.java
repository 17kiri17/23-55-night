package net.harshwinter.survival;

import net.harshwinter.temperature.Room;
import net.harshwinter.temperature.Seasons;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.harshwinter.registry.ModItems;

import java.util.List;

/**
 * Зимние волки: зимой дикие волки голодны и нападают на людей (ночью — всегда, днём — иногда).
 * Зимними ночами вокруг игроков появляются стаи. Утром голодные стаи уходят.
 * Приручённые волки мёрзнут на морозе, если на них нет меховой попоны.
 */
public final class WinterWolves {
    private static final String HUNGRY = "harshwinter_hungry";
    private static final int MAX_HUNGRY = 10;

    /** Раз в 2 секунды в Верхнем мире. */
    public static void tick(ServerLevel level) {
        boolean winter = Seasons.season(level) == Seasons.Season.WINTER;
        boolean night = !level.isDay();
        RandomSource r = level.getRandom();

        List<? extends Wolf> wolves = level.getEntities(EntityType.WOLF, w -> true);
        int hungryCount = 0;
        for (Wolf w : wolves) {
            boolean hungry = w.getPersistentData().getBoolean(HUNGRY);
            if (hungry) hungryCount++;

            if (w.isTame()) {
                if (level.getGameTime() % 200 == 0) freezeCheck(level, w);
                continue;
            }
            // Утром голодная стая уходит, если рядом нет игроков
            if (hungry && !night && level.getNearestPlayer(w, 48.0) == null) {
                w.discard();
                continue;
            }
            if (!winter) continue;
            if (w.getTarget() != null || w.isBaby()) continue;
            if (!night && r.nextFloat() > 0.25F) continue;
            ServerPlayer target = (ServerPlayer) level.getNearestPlayer(w.getX(), w.getY(), w.getZ(), night ? 32.0 : 16.0,
                    p -> !((ServerPlayer) p).isCreative() && !p.isSpectator());
            if (target != null) {
                w.setPersistentAngerTarget(target.getUUID());
                w.startPersistentAngerTimer();
                w.setTarget(target);
            }
        }

        // Зимней ночью — стая
        if (winter && night && hungryCount < MAX_HUNGRY && level.getGameTime() % 1200 == 0) {
            for (ServerPlayer p : level.players()) {
                if (p.isCreative() || p.isSpectator() || r.nextFloat() > 0.3F) continue;
                spawnPack(level, p, r);
            }
        }
    }

    private static void spawnPack(ServerLevel level, ServerPlayer target, RandomSource r) {
        double angle = r.nextDouble() * Math.PI * 2;
        double dist = 26 + r.nextInt(10);
        int x = (int) (target.getX() + Math.cos(angle) * dist);
        int z = (int) (target.getZ() + Math.sin(angle) * dist);
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        if (!level.getBlockState(top.below()).isSolid() || !level.getFluidState(top).isEmpty()) return;
        int n = 3 + r.nextInt(3);
        for (int i = 0; i < n; i++) {
            Wolf w = EntityType.WOLF.create(level);
            if (w == null) return;
            w.moveTo(top.getX() + 0.5 + r.nextInt(3) - 1, top.getY(), top.getZ() + 0.5 + r.nextInt(3) - 1,
                    r.nextFloat() * 360F, 0);
            w.finalizeSpawn(level, level.getCurrentDifficultyAt(top), MobSpawnType.EVENT, null);
            w.getPersistentData().putBoolean(HUNGRY, true);
            w.setPersistentAngerTarget(target.getUUID());
            w.startPersistentAngerTimer();
            w.setTarget(target);
            level.addFreshEntity(w);
        }
        level.playSound(null, top, SoundEvents.WOLF_HOWL, SoundSource.HOSTILE, 3.0F, 0.9F);
    }

    /** Приручённый волк на морозе без попоны мёрзнет. */
    private static void freezeCheck(ServerLevel level, Wolf w) {
        BlockPos pos = w.blockPosition();
        Room.Result room = Room.analyze(level, pos);
        float ins = room.enclosed() ? room.insulation() : 0.0F;
        float t = TemperatureLogic.ambient(level, pos.above(), ins) + room.heating() + 12.0F; // свой мех
        ItemStack armor = w.getBodyArmorItem();
        if (armor.is(ModItems.WOLF_COAT.get())) t += 25.0F;
        if (t < -5.0F) {
            w.hurt(w.damageSources().freeze(), 1.0F);
            level.playSound(null, pos, SoundEvents.WOLF_WHINE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
    }

    private WinterWolves() {}
}
