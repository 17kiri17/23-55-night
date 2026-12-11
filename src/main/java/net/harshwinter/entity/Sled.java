package net.harshwinter.entity;

import net.harshwinter.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Сани. Легко скользят по снегу и льду, по голой земле едва двигаются.
 * Запряжённые волки (собачья упряжь) бегут впереди и разгоняют сани — чем больше собак, тем быстрее.
 */
public class Sled extends Boat {
    private static final EntityDataAccessor<Integer> DOGS = SynchedEntityData.defineId(Sled.class, EntityDataSerializers.INT);
    public static final int MAX_DOGS = 6;

    public Sled(EntityType<? extends Boat> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DOGS, 0);
    }

    public int dogs() {
        return entityData.get(DOGS);
    }

    @Override
    public Item getDropItem() {
        return ModItems.SLED.get();
    }

    private static boolean slippery(BlockState s) {
        return s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)
                || s.is(Blocks.ICE) || s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE) || s.is(Blocks.FROSTED_ICE);
    }

    /** Трение о землю: по снегу скользит, по земле — тяжело тянуть. */
    @Override
    public float getGroundFriction() {
        BlockPos below = BlockPos.containing(getX(), getY() - 0.1, getZ());
        BlockState s = level().getBlockState(below);
        BlockState at = level().getBlockState(blockPosition());
        if (slippery(s) || slippery(at)) return s.is(Blocks.BLUE_ICE) || s.is(Blocks.PACKED_ICE) ? 0.95F : 0.9F;
        return 0.35F;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        // Сани не ломаются от падения, в отличие от лодки
        if (onGround) resetFallDistance();
    }

    @Override
    public void tick() {
        super.tick();
        Player rider = getControllingPassenger() instanceof Player p ? p : null;

        if (!level().isClientSide && level() instanceof ServerLevel server) {
            List<Wolf> team = rider == null ? List.of() : harnessed(rider);
            if (tickCount % 10 == 0) entityData.set(DOGS, Math.min(MAX_DOGS, team.size()));
            placeTeam(team);
        }

        // Ускорение от собак считается у того, кто управляет (клиент игрока)
        if (rider != null && isControlledByLocalInstance() && dogs() > 0 && rider.zza > 0 && onSnowOrIce()) {
            float yaw = getYRot() * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
            Vec3 v = getDeltaMovement().add(forward.scale(0.018 * dogs()));
            double max = 0.45 + 0.08 * dogs();
            double h = Math.sqrt(v.x * v.x + v.z * v.z);
            if (h > max) v = new Vec3(v.x / h * max, v.y, v.z / h * max);
            setDeltaMovement(v);
        }
    }

    private boolean onSnowOrIce() {
        return getGroundFriction() > 0.5F;
    }

    private List<Wolf> harnessed(Player owner) {
        return level().getEntitiesOfClass(Wolf.class, getBoundingBox().inflate(16.0),
                w -> w.isTame() && w.isOwnedBy(owner) && DogHarness.isHarnessed(w) && !w.isBaby());
    }

    /** Собаки бегут парами впереди саней. */
    private void placeTeam(List<Wolf> team) {
        if (team.isEmpty()) return;
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 right = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
        for (int i = 0; i < Math.min(team.size(), MAX_DOGS); i++) {
            Wolf w = team.get(i);
            double dist = 2.6 + (i / 2) * 1.4;
            double side = (i % 2 == 0 ? -0.55 : 0.55);
            Vec3 target = position().add(forward.scale(dist)).add(right.scale(side));
            if (w.isOrderedToSit()) w.setOrderedToSit(false);
            w.getNavigation().stop();
            w.moveTo(target.x, getY(), target.z, getYRot(), 0.0F);
            w.setYHeadRot(getYRot());
            w.setDeltaMovement(getDeltaMovement());
        }
    }
}
