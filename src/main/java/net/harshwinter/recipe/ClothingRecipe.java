package net.harshwinter.recipe;

import net.harshwinter.registry.ModDataComponents;
import net.harshwinter.registry.ModItems;
import net.harshwinter.registry.ModRecipes;
import net.harshwinter.survival.Clothing;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Шитьё одежды: материал (F, все одного вида) + нить (S) по форме.
 * Шапка: FSF / F.F   Шарф: FSF   Тулуп: F.F / FSF / FFF   Штаны: FFF / FSF / F.F   Валенки: F.F / FSF
 */
public class ClothingRecipe extends CustomRecipe {
    private static final String[][] PATTERNS = {
            {"FSF", "F F"},
            {"FSF"},
            {"F F", "FSF", "FFF"},
            {"FFF", "FSF", "F F"},
            {"F F", "FSF"},
    };

    public ClothingRecipe(CraftingBookCategory category) {
        super(category);
    }

    private record Match(Clothing.Slot slot, Clothing.Material material) {}

    private static Match match(CraftingInput in) {
        int w = in.width(), h = in.height();
        for (int pi = 0; pi < PATTERNS.length; pi++) {
            String[] p = PATTERNS[pi];
            if (p.length != h || p[0].length() != w) continue;
            Clothing.Material mat = null;
            boolean ok = true;
            for (int y = 0; y < h && ok; y++) {
                for (int x = 0; x < w && ok; x++) {
                    ItemStack s = in.getItem(x, y);
                    char c = p[y].charAt(x);
                    if (c == ' ') ok = s.isEmpty();
                    else if (c == 'S') ok = s.is(Items.STRING);
                    else {
                        Clothing.Material m = Clothing.Material.of(s);
                        if (m == null || (mat != null && m != mat)) ok = false;
                        else mat = m;
                    }
                }
            }
            if (ok && mat != null) return new Match(Clothing.Slot.values()[pi], mat);
        }
        return null;
    }

    public static Item itemFor(Clothing.Slot slot) {
        return switch (slot) {
            case HAT -> ModItems.FUR_HAT.get();
            case SCARF -> ModItems.FUR_SCARF.get();
            case JACKET -> ModItems.FUR_JACKET.get();
            case PANTS -> ModItems.FUR_TROUSERS.get();
            case BOOTS -> ModItems.FELT_BOOTS.get();
        };
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return match(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Match m = match(input);
        if (m == null) return ItemStack.EMPTY;
        ItemStack out = new ItemStack(itemFor(m.slot()));
        out.set(ModDataComponents.CLOTH_MATERIAL.get(), m.material().key);
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.CLOTHING.get();
    }
}
