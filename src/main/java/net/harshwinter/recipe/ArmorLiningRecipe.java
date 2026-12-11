package net.harshwinter.recipe;

import net.harshwinter.registry.ModDataComponents;
import net.harshwinter.registry.ModItems;
import net.harshwinter.registry.ModRecipes;
import net.harshwinter.temperature.ArmorWarmth;
import net.minecraft.core.HolderLookup;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Утепление брони на верстаке (без формы):
 * часть брони + шерсть (шлем/ботинки 2, нагрудник 4, поножи 3) → шерстяная подкладка;
 * часть брони + мех в том же количестве → меховая подкладка. Подкладку можно заменить на лучшую.
 */
public class ArmorLiningRecipe extends CustomRecipe {

    public ArmorLiningRecipe(CraftingBookCategory category) {
        super(category);
    }

    private record Parsed(ItemStack armor, int lining) {}

    private static Parsed parse(CraftingInput input) {
        ItemStack armor = ItemStack.EMPTY;
        int fur = 0, wool = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof ArmorItem a && a.getType() != ArmorItem.Type.BODY) {
                if (!armor.isEmpty()) return null;
                armor = s;
            } else if (s.is(net.harshwinter.item.Pelts.FURS)) {
                fur++;
            } else if (s.is(ItemTags.WOOL)) {
                wool++;
            } else {
                return null;
            }
        }
        if (armor.isEmpty() || (fur > 0 && wool > 0)) return null;
        int cost = ArmorWarmth.liningCost(((ArmorItem) armor.getItem()).getType());
        int lining;
        if (fur == cost) lining = ArmorWarmth.LINING_FUR;
        else if (wool == cost) lining = ArmorWarmth.LINING_WOOL;
        else return null;
        if (ArmorWarmth.lining(armor) >= lining) return null; // уже утеплено так же или лучше
        return new Parsed(armor, lining);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return parse(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Parsed p = parse(input);
        if (p == null) return ItemStack.EMPTY;
        ItemStack result = p.armor().copyWithCount(1);
        result.set(ModDataComponents.LINING.get(), p.lining());
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.ARMOR_LINING.get();
    }
}
