package net.harshwinter.item;

import net.harshwinter.blizzard.BlizzardManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Барометр: ПКМ — прогноз бурь в Верхнем мире. */
public class BarometerItem extends Item {
    public BarometerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            player.displayClientMessage(BlizzardManager.forecast(server.getServer().overworld()), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
