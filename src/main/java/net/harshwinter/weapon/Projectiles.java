package net.harshwinter.weapon;

import net.harshwinter.registry.ModEntities;
import net.harshwinter.registry.ModItems;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Камешек (рогатка) и бола (метательные грузы на верёвке, опутывает ноги). */
public final class Projectiles {

    public static class Pebble extends ThrowableItemProjectile {
        private float damage = 3.0F;

        public Pebble(EntityType<? extends Pebble> type, Level level) {
            super(type, level);
        }

        public Pebble(Level level, LivingEntity owner, float damage) {
            super(ModEntities.PEBBLE.get(), owner, level);
            this.damage = damage;
        }

        @Override
        protected Item getDefaultItem() {
            return ModItems.PEBBLE.get();
        }

        @Override
        protected void onHitEntity(EntityHitResult result) {
            super.onHitEntity(result);
            result.getEntity().hurt(damageSources().thrown(this, getOwner()), damage);
        }

        @Override
        protected void onHit(HitResult result) {
            super.onHit(result);
            if (!level().isClientSide) {
                if (result.getType() == HitResult.Type.BLOCK && random.nextInt(2) == 0) spawnAtLocation(getDefaultItem());
                discard();
            }
        }
    }

    public static class Bola extends ThrowableItemProjectile {
        public Bola(EntityType<? extends Bola> type, Level level) {
            super(type, level);
        }

        public Bola(Level level, LivingEntity owner) {
            super(ModEntities.BOLA.get(), owner, level);
        }

        @Override
        protected Item getDefaultItem() {
            return ModItems.BOLA.get();
        }

        @Override
        protected double getDefaultGravity() {
            return 0.05;
        }

        @Override
        protected void onHitEntity(EntityHitResult result) {
            super.onHitEntity(result);
            if (result.getEntity() instanceof LivingEntity living) {
                living.hurt(damageSources().thrown(this, getOwner()), 2.0F);
                // опутывает ноги: зверь почти не может бежать
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 4));
            }
        }

        @Override
        protected void onHit(HitResult result) {
            super.onHit(result);
            if (!level().isClientSide) {
                if (random.nextFloat() < 0.75F) spawnAtLocation(new ItemStack(getDefaultItem()));
                discard();
            }
        }
    }

    private Projectiles() {}
}
