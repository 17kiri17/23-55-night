package net.harshwinter.item;

import net.harshwinter.fire.FireManager;
import net.harshwinter.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Лучковое сверло. Наведи на потухший костёр, печь или прогоревший факел и держи ПКМ 3 секунды.
 * Нужен трут в инвентаре. Под дождём и в бурю на улице разжечь намного труднее.
 */
public class FireDrillItem extends Item {
    public static final int USE_TIME = 60;

    public FireDrillItem(Properties properties) {
        super(properties);
    }

    private static BlockHitResult target(Level level, Player player) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    private static ItemStack findTinder(Player player) {
        for (ItemStack s : player.getInventory().items) {
            if (s.is(ModItems.TINDER.get())) return s;
        }
        for (ItemStack s : player.getInventory().offhand) {
            if (s.is(ModItems.TINDER.get())) return s;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hit = target(level, player);
        if (hit == null || !FireManager.canIgnite(level.getBlockState(hit.getBlockPos()))) {
            return InteractionResultHolder.pass(stack);
        }
        if (!player.hasInfiniteMaterials() && findTinder(player).isEmpty()) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.harshwinter.need_tinder")
                        .withStyle(ChatFormatting.YELLOW), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BRUSH;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_TIME;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof Player player)) return;
        BlockHitResult hit = target(level, player);
        if (hit == null) {
            player.releaseUsingItem();
            return;
        }
        if (level.isClientSide && remaining % 4 == 0) {
            BlockPos p = hit.getBlockPos();
            level.addParticle(ParticleTypes.SMOKE, hit.getLocation().x, hit.getLocation().y + 0.1, hit.getLocation().z,
                    0, 0.02, 0);
            if (remaining < USE_TIME / 2) {
                level.addParticle(ParticleTypes.SMALL_FLAME, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, 0, 0.01, 0);
            }
        }
        if (!level.isClientSide && remaining % 10 == 0) {
            level.playSound(null, player.blockPosition(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 0.5F, 0.7F);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof Player player) || level.isClientSide) return stack;
        BlockHitResult hit = target(level, player);
        if (hit == null) return stack;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!FireManager.canIgnite(state)) return stack;

        if (!player.hasInfiniteMaterials()) {
            ItemStack tinder = findTinder(player);
            if (tinder.isEmpty()) return stack;
            tinder.shrink(1);
            stack.hurtAndBreak(1, player, player.getUsedItemHand() == InteractionHand.MAIN_HAND
                    ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        }
        float chance = FireManager.ignitionChance(level, pos, 0.75F);
        if (level.random.nextFloat() < chance && FireManager.ignite(level, pos, state, player)) {
            player.displayClientMessage(Component.translatable("message.harshwinter.ignited")
                    .withStyle(ChatFormatting.GOLD), true);
        } else {
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.6F);
            player.displayClientMessage(Component.translatable(chance < 0.5F
                    ? "message.harshwinter.ignite_failed_wind" : "message.harshwinter.ignite_failed")
                    .withStyle(ChatFormatting.GRAY), true);
        }
        return stack;
    }
}
