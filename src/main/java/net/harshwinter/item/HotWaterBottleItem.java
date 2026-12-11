package net.harshwinter.item;

import net.harshwinter.registry.ModDataComponents;
import net.harshwinter.temperature.HeatSources;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Грелка. Пока она горячая и лежит в инвентаре — даёт тепло и понемногу остывает.
 * Нагреть: ПКМ по горящему костру, огню, лаве или печке-обогревателю.
 */
public class HotWaterBottleItem extends Item {
    /** Запас тепла в секундах (10 минут). */
    public static final int MAX_HEAT = 600;
    /** Сколько °C даёт горячая грелка. */
    public static final float WARMTH = 10.0F;

    public HotWaterBottleItem(Properties properties) {
        super(properties);
    }

    public static int getHeat(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.HEAT.get(), 0);
    }

    public static void setHeat(ItemStack stack, int heat) {
        stack.set(ModDataComponents.HEAT.get(), Mth.clamp(heat, 0, MAX_HEAT));
    }

    public static boolean isHot(ItemStack stack) {
        return stack.getItem() instanceof HotWaterBottleItem && getHeat(stack) > 0;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        // Огонь часто стоит над блоком, по которому кликнули
        boolean hotBlock = HeatSources.canHeatBottle(state)
                || HeatSources.canHeatBottle(level.getBlockState(pos.relative(ctx.getClickedFace())));
        if (!hotBlock) {
            return InteractionResult.PASS;
        }
        ItemStack stack = ctx.getItemInHand();
        if (!level.isClientSide) {
            setHeat(stack, MAX_HEAT);
            level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 0.8F, 1.3F);
            level.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 0.6F, 1.0F);
            if (ctx.getPlayer() != null) {
                ctx.getPlayer().displayClientMessage(
                        Component.translatable("message.harshwinter.bottle_heated").withStyle(ChatFormatting.GOLD), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getHeat(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getHeat(stack) / MAX_HEAT);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float f = (float) getHeat(stack) / MAX_HEAT;
        // от синего (остыла) к оранжевому (горячая)
        int r = (int) Mth.lerp(f, 80, 255);
        int g = (int) Mth.lerp(f, 140, 120);
        int b = (int) Mth.lerp(f, 255, 30);
        return (r << 16) | (g << 8) | b;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int heat = getHeat(stack);
        if (heat > 0) {
            tooltip.add(Component.translatable("tooltip.harshwinter.bottle_hot",
                    String.format("%d:%02d", heat / 60, heat % 60)).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("tooltip.harshwinter.warmth_bonus", (int) WARMTH)
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.harshwinter.bottle_cold").withStyle(ChatFormatting.AQUA));
        }
    }
}
