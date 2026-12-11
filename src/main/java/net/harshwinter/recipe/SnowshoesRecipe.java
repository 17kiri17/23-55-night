package net.harshwinter.recipe;

import net.harshwinter.registry.ModDataComponents;
import net.harshwinter.registry.ModItems;
import net.harshwinter.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Любые ботинки + снегоступы → ботинки со снегоступами. */
public class SnowshoesRecipe extends CustomRecipe {
    public SnowshoesRecipe(CraftingBookCategory category) {
        super(category);
    }

    private static ItemStack boots(CraftingInput input) {
        ItemStack boots = ItemStack.EMPTY;
        int shoes = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof ArmorItem a && a.getType() == ArmorItem.Type.BOOTS && boots.isEmpty()) boots = s;
            else if (s.is(ModItems.SNOWSHOES.get())) shoes++;
            else return ItemStack.EMPTY;
        }
        if (shoes != 1 || boots.isEmpty() || Boolean.TRUE.equals(boots.get(ModDataComponents.SNOWSHOES.get()))) {
            return ItemStack.EMPTY;
        }
        return boots;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !boots(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack b = boots(input);
        if (b.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = b.copyWithCount(1);
        out.set(ModDataComponents.SNOWSHOES.get(), true);
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.SNOWSHOES.get();
    }
}
