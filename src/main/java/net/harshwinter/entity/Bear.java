package net.harshwinter.entity;

import net.harshwinter.registry.ModEntities;
import net.harshwinter.temperature.Seasons;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Бурый медведь. Летом и весной не трогает, если не злить и не подходить к медвежатам.
 * Осенью голоден перед спячкой и нападает, если подойти близко.
 * Зимой — шатун: не спит, голодный и злой, нападает издалека.
 */
public class Bear extends PolarBear {
    public Bear(EntityType<? extends PolarBear> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PolarBear.createAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                target -> {
                    Seasons.Season s = Seasons.season(level());
                    if (s == Seasons.Season.WINTER) return true;
                    return s == Seasons.Season.AUTUMN && distanceToSqr(target) < 36.0;
                }));
    }

    @Nullable
    @Override
    public PolarBear getBreedOffspring(ServerLevel level, AgeableMob other) {
        return ModEntities.BEAR.get().create(level);
    }

    @Override
    public float getVoicePitch() {
        return 0.8F + (random.nextFloat() - 0.5F) * 0.1F;
    }
}
