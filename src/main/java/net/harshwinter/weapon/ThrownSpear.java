package net.harshwinter.weapon;

import net.harshwinter.registry.ModEntities;
import net.harshwinter.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Брошенное копьё: попадает один раз, падает рядом с целью, его можно подобрать. */
public class ThrownSpear extends AbstractArrow {
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(ThrownSpear.class, EntityDataSerializers.ITEM_STACK);
    private float damage = 6.0F;
    private boolean dealtDamage;

    public ThrownSpear(EntityType<? extends ThrownSpear> type, Level level) {
        super(type, level);
    }

    public ThrownSpear(Level level, LivingEntity owner, ItemStack stack, float damage) {
        super(ModEntities.SPEAR.get(), owner, level, stack, null);
        this.damage = damage;
        entityData.set(ITEM, stack.copy());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ITEM, ItemStack.EMPTY);
    }

    public ItemStack item() {
        ItemStack s = entityData.get(ITEM);
        return s.isEmpty() ? new ItemStack(ModItems.FLINT_SPEAR.get()) : s;
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(ModItems.FLINT_SPEAR.get());
    }

    @Override
    public void tick() {
        if (inGroundTime > 4) dealtDamage = true;
        super.tick();
    }

    @Nullable
    @Override
    protected net.minecraft.world.phys.EntityHitResult findHitEntity(Vec3 start, Vec3 end) {
        return dealtDamage ? null : super.findHitEntity(start, end);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        Entity owner = getOwner();
        DamageSource src = damageSources().arrow(this, owner == null ? this : owner);
        dealtDamage = true;
        if (target.hurt(src, damage) && target instanceof LivingEntity living) {
            doKnockback(living, src);
            doPostHurtEffects(living);
        }
        setDeltaMovement(getDeltaMovement().multiply(-0.01, -0.1, -0.01));
        playSound(SoundEvents.TRIDENT_HIT, 1.0F, 1.0F);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    @Override
    protected void tickDespawn() {
        // копьё игрока не исчезает, пока его не подберут
        if (pickup != Pickup.ALLOWED) super.tickDespawn();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("SpearDamage", damage);
        tag.putBoolean("DealtDamage", dealtDamage);
        if (!entityData.get(ITEM).isEmpty()) tag.put("SpearItem", entityData.get(ITEM).save(registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        damage = tag.getFloat("SpearDamage");
        dealtDamage = tag.getBoolean("DealtDamage");
        if (tag.contains("SpearItem")) {
            entityData.set(ITEM, ItemStack.parseOptional(registryAccess(), tag.getCompound("SpearItem")));
        }
    }
}
