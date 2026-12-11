package net.harshwinter.item;

import net.harshwinter.survival.Clothing;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Меховая одежда, которая носится ПОД бронёй (свои 5 слотов, окно — клавиша K). ПКМ — надеть. */
public class ClothingItem extends Item {
    private final Clothing.Slot slot;

    public ClothingItem(Clothing.Slot slot, Properties properties) {
        super(properties);
        this.slot = slot;
    }

    public Clothing.Slot slot() {
        return slot;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.harshwinter.clothing." + slot.key,
                Component.translatable("cloth.harshwinter." + Clothing.material(stack).key));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            ItemStack old = Clothing.equip(player, stack);
            player.setItemInHand(hand, old);
            player.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.0F, 1.0F);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.harshwinter.warmth", Clothing.warmth(stack)).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.harshwinter.under_armor").withStyle(ChatFormatting.GRAY));
    }
}
