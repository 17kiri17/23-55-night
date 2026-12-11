package net.harshwinter.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Суп из котелка: после еды остаётся миска. */
public class SoupItem extends Item {
    public SoupItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (entity instanceof Player player && !player.hasInfiniteMaterials()) {
            ItemStack bowl = new ItemStack(Items.BOWL);
            if (result.isEmpty()) return bowl;
            if (!player.getInventory().add(bowl)) player.drop(bowl, false);
        }
        return result;
    }
}
