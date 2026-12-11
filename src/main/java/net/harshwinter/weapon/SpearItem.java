package net.harshwinter.weapon;

import net.harshwinter.HarshWinter;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

/**
 * Копьё: бьёт дальше обычного оружия (+1 к дальности удара), а если зажать ПКМ и отпустить — летит.
 * Брошенное копьё можно подобрать.
 */
public class SpearItem extends Item {
    private final float throwDamage;
    private final float throwSpeed;

    public SpearItem(float meleeDamage, float attackSpeed, float throwDamage, float throwSpeed, float extraReach, Properties props) {
        this(meleeDamage, attackSpeed, throwDamage, throwSpeed, extraReach, 0.0F, props);
    }

    /** Оружие ближнего боя без броска (рогатина, дубина) — throwSpeed = 0. */
    public SpearItem(float meleeDamage, float attackSpeed, float throwDamage, float throwSpeed, float extraReach,
                     float knockback, Properties props) {
        super(props.attributes(attributes(meleeDamage, attackSpeed, extraReach, knockback)));
        this.throwDamage = throwDamage;
        this.throwSpeed = throwSpeed;
    }

    public static ItemAttributeModifiers attributes(float damage, float speed, float reach, float knockback) {
        ItemAttributeModifiers.Builder b = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, damage - 1.0F,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, speed,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
        if (reach > 0) {
            b.add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(HarshWinter.id("weapon_reach"), reach,
                    AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
        }
        if (knockback > 0) {
            b.add(Attributes.ATTACK_KNOCKBACK, new AttributeModifier(HarshWinter.id("weapon_knockback"), knockback,
                    AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
        }
        return b.build();
    }

    public float throwDamage() {
        return throwDamage;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
        return true;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return throwSpeed > 0 ? UseAnim.SPEAR : UseAnim.NONE;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (throwSpeed <= 0 || stack.getDamageValue() >= stack.getMaxDamage() - 1) return InteractionResultHolder.pass(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player)) return;
        int charge = getUseDuration(stack, entity) - timeLeft;
        if (charge < 10) return;
        float power = Math.min(1.0F, charge / 20.0F);
        if (!level.isClientSide) {
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
            ThrownSpear spear = new ThrownSpear(level, player, stack.copyWithCount(1), throwDamage * (0.5F + 0.5F * power));
            spear.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, throwSpeed * (0.6F + 0.4F * power), 1.0F);
            if (player.hasInfiniteMaterials()) spear.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            level.addFreshEntity(spear);
            level.playSound(null, spear, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.1F);
            if (!player.hasInfiniteMaterials()) player.getInventory().removeItem(stack);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
    }
}
