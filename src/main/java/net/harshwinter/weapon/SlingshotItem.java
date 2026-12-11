package net.harshwinter.weapon;

import net.harshwinter.registry.ModItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Рогатка: натяни (ПКМ) и отпусти — стреляет камешками. Тихо и дёшево, хороша против мелкой дичи. */
public class SlingshotItem extends Item {
    public SlingshotItem(Properties props) {
        super(props);
    }

    private static ItemStack ammo(Player p) {
        if (p.getOffhandItem().is(ModItems.PEBBLE.get())) return p.getOffhandItem();
        for (ItemStack s : p.getInventory().items) if (s.is(ModItems.PEBBLE.get())) return s;
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.hasInfiniteMaterials() && ammo(player).isEmpty()) return InteractionResultHolder.fail(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player)) return;
        float power = BowItem.getPowerForTime(getUseDuration(stack, entity) - timeLeft);
        if (power < 0.15F) return;
        ItemStack ammo = ammo(player);
        if (ammo.isEmpty() && !player.hasInfiniteMaterials()) return;
        if (!level.isClientSide) {
            Projectiles.Pebble p = new Projectiles.Pebble(level, player, 2.0F + 4.0F * power);
            p.setItem(new ItemStack(ModItems.PEBBLE.get()));
            p.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, power * 2.2F, 1.0F);
            level.addFreshEntity(p);
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS,
                0.6F, 1.5F + power * 0.3F);
        if (!player.hasInfiniteMaterials()) ammo.shrink(1);
    }
}
