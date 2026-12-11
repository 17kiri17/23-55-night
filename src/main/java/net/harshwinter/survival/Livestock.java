package net.harshwinter.survival;

import net.harshwinter.temperature.Room;
import net.harshwinter.temperature.Seasons;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.Level;

/**
 * Скот зимой: коровы, овцы, свиньи, куры, козы и лошади на морозе мёрзнут и получают урон,
 * если их не держать в хлеву (замкнутое помещение). Зимой без тёплого хлева (отопление от +5°) они не размножаются.
 */
public final class Livestock {
    public static boolean isLivestock(Object e) {
        return e instanceof Cow || e instanceof Sheep || e instanceof Pig || e instanceof Chicken
                || e instanceof Goat || e instanceof AbstractHorse || e instanceof Rabbit;
    }

    /** Насколько тепло животному: температура вокруг + свой мех/перо. */
    public static float warmth(Level level, Animal a) {
        BlockPos pos = a.blockPosition();
        Room.Result room = Room.analyze(level, pos);
        float ins = room.enclosed() ? room.insulation() : 0.0F;
        float own = a instanceof Sheep s && !s.isSheared() ? 16.0F : a instanceof Goat ? 14.0F : 8.0F;
        return TemperatureLogic.ambient(level, pos.above(), ins) + room.heating() + own;
    }

    /** Можно ли сейчас размножаться (зимой — только в тёплом хлеву). */
    public static boolean canBreed(Level level, Animal a) {
        if (Seasons.season(level) != Seasons.Season.WINTER) return true;
        Room.Result room = Room.analyze(level, a.blockPosition());
        return room.enclosed() && room.heating() >= 5.0F;
    }

    /** Раз в 10 секунд в Верхнем мире. */
    public static void tick(ServerLevel level) {
        if (Seasons.season(level) != Seasons.Season.WINTER) return;
        java.util.Set<Animal> seen = new java.util.HashSet<>();
        for (ServerPlayer p : level.players()) {
            for (Animal a : level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(48), Livestock::isLivestock)) {
                if (!seen.add(a)) continue;
                if (warmth(level, a) < -8.0F) a.hurt(a.damageSources().freeze(), 1.0F);
            }
        }
    }

    private Livestock() {}
}
