package net.harshwinter.weapon;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Бола: ПКМ — бросить. Опутывает ноги цели на 5 секунд — удобно ловить оленей. */
public class BolaItem extends Item {
    public BolaItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITCH_THROW, SoundSource.PLAYERS, 0.6F, 0.8F);
        if (!level.isClientSide) {
            Projectiles.Bola b = new Projectiles.Bola(level, player);
            b.setItem(stack.copyWithCount(1));
            b.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.3F, 1.0F);
            level.addFreshEntity(b);
        }
        player.getCooldowns().addCooldown(this, 20);
        if (!player.hasInfiniteMaterials()) stack.shrink(1);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
