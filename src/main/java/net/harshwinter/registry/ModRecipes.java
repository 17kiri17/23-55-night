package net.harshwinter.registry;

import net.harshwinter.HarshWinter;
import net.harshwinter.recipe.ArmorLiningRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, HarshWinter.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<ArmorLiningRecipe>> ARMOR_LINING =
            SERIALIZERS.register("armor_lining", () -> new SimpleCraftingRecipeSerializer<>(ArmorLiningRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<net.harshwinter.recipe.SnowshoesRecipe>> SNOWSHOES =
            SERIALIZERS.register("snowshoes", () -> new SimpleCraftingRecipeSerializer<>(net.harshwinter.recipe.SnowshoesRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<net.harshwinter.recipe.ClothingRecipe>> CLOTHING =
            SERIALIZERS.register("clothing", () -> new SimpleCraftingRecipeSerializer<>(net.harshwinter.recipe.ClothingRecipe::new));

    private ModRecipes() {}
}
