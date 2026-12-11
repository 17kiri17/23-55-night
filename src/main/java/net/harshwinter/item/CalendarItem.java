package net.harshwinter.item;

import net.harshwinter.temperature.Seasons;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Календарь: ПКМ — какой сейчас сезон, какой день и сколько осталось до следующего. В руке — сезон на экране. */
public class CalendarItem extends Item {
    public CalendarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            Seasons.Date d = Seasons.date(level);
            player.sendSystemMessage(Component.translatable("calendar.harshwinter.today",
                    Component.translatable(d.season().translationKey()).withStyle(d.season().color),
                    d.dayInSeason() + 1, d.daysPerSeason()));
            Seasons.Season next = d.season().next();
            player.sendSystemMessage(Component.translatable("calendar.harshwinter.next",
                    Component.translatable(next.translationKey()).withStyle(next.color), d.daysLeft())
                    .withStyle(ChatFormatting.GRAY));
            player.sendSystemMessage(Component.translatable("calendar.harshwinter.tip." + d.season().key)
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
