package net.harshwinter.block;

import net.harshwinter.registry.ModBlockEntities;
import net.harshwinter.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public class CookingPotBlockEntity extends BlockEntity {
    public static final int MAX_INGREDIENTS = 6;
    public static final int COOK_TIME = 20 * 20;

    private final List<ItemStack> ingredients = new ArrayList<>();
    private ItemStack result = ItemStack.EMPTY;
    private int progress;
    private boolean hot;

    public CookingPotBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COOKING_POT.get(), pos, state);
    }

    // ---------------------------------------------------------------- рецепты

    private enum Kind { FISH, MEAT, MUSHROOM, GRAIN, VEGETABLE }

    private static Kind kind(ItemStack s) {
        if (s.is(ItemTags.FISHES)) return Kind.FISH;
        if (s.is(net.harshwinter.block.DryingRackBlock.JERKY_MEAT) || s.is(ModItems.JERKY.get())
                || s.is(Items.COOKED_BEEF) || s.is(Items.COOKED_PORKCHOP) || s.is(Items.COOKED_CHICKEN)
                || s.is(Items.COOKED_MUTTON) || s.is(Items.COOKED_RABBIT) || s.is(ModItems.COOKED_VENISON.get())) return Kind.MEAT;
        if (s.is(Items.BROWN_MUSHROOM) || s.is(Items.RED_MUSHROOM)) return Kind.MUSHROOM;
        if (s.is(Items.WHEAT)) return Kind.GRAIN;
        if (s.is(Items.CARROT) || s.is(Items.POTATO) || s.is(Items.BAKED_POTATO) || s.is(Items.BEETROOT)
                || s.is(Items.PUMPKIN) || s.is(Items.KELP) || s.is(Items.DRIED_KELP)) return Kind.VEGETABLE;
        return null;
    }

    public static boolean isIngredient(ItemStack s) {
        return !s.isEmpty() && kind(s) != null;
    }

    /** Что получится из продуктов. */
    public static Item resultFor(List<ItemStack> items) {
        int fish = 0, meat = 0, mush = 0, grain = 0, veg = 0;
        for (ItemStack s : items) {
            Kind k = kind(s);
            if (k == null) continue;
            switch (k) {
                case FISH -> fish++;
                case MEAT -> meat++;
                case MUSHROOM -> mush++;
                case GRAIN -> grain++;
                case VEGETABLE -> veg++;
            }
        }
        if (fish > 0) return ModItems.FISH_SOUP.get();
        if (meat > 0) return ModItems.MEAT_STEW.get();
        if (mush >= 2) return Items.MUSHROOM_STEW;
        if (grain >= 2) return ModItems.PORRIDGE.get();
        if (veg >= 1 && items.size() >= 2) return ModItems.VEGETABLE_SOUP.get();
        return ModItems.SPOILED_FOOD.get();
    }

    // ---------------------------------------------------------------- работа

    public static void serverTick(Level level, BlockPos pos, BlockState state, CookingPotBlockEntity be) {
        if (state.getValue(CookingPotBlock.CONTENT) != CookingPotBlock.Content.COOKING) return;
        if (be.ingredients.size() < 2) return;
        if (level.getGameTime() % 10 == 0) be.hot = CookingPotBlock.heated(level, pos);
        if (!be.hot) return;
        be.progress++;
        if (be.progress >= COOK_TIME) {
            Item out = resultFor(be.ingredients);
            be.result = new ItemStack(out, Math.max(2, be.ingredients.size()));
            be.ingredients.clear();
            be.progress = 0;
            level.setBlock(pos, state.setValue(CookingPotBlock.CONTENT, CookingPotBlock.Content.SOUP), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8F, 0.8F);
            be.setChanged();
        }
    }

    public boolean addIngredient(ItemStack s) {
        if (ingredients.size() >= MAX_INGREDIENTS || !result.isEmpty()) return false;
        ingredients.add(s);
        progress = 0;
        setChanged();
        return true;
    }

    public int servings() {
        return result.getCount();
    }

    public ItemStack takeServing() {
        if (result.isEmpty()) return ItemStack.EMPTY;
        ItemStack one = result.copyWithCount(1);
        result.shrink(1);
        setChanged();
        return one;
    }

    public List<ItemStack> dump() {
        List<ItemStack> out = new ArrayList<>(ingredients);
        ingredients.clear();
        result = ItemStack.EMPTY;
        progress = 0;
        setChanged();
        return out;
    }

    public Component info(boolean heated) {
        if (!result.isEmpty()) {
            return Component.translatable("message.harshwinter.pot_ready", result.getHoverName(), result.getCount())
                    .withStyle(ChatFormatting.GOLD);
        }
        if (ingredients.isEmpty()) {
            return Component.translatable("message.harshwinter.pot_water").withStyle(ChatFormatting.AQUA);
        }
        if (!heated) return Component.translatable("message.harshwinter.pot_cold").withStyle(ChatFormatting.YELLOW);
        if (ingredients.size() < 2) return Component.translatable("message.harshwinter.pot_more").withStyle(ChatFormatting.YELLOW);
        return Component.translatable("message.harshwinter.pot_cooking", ingredients.size(),
                progress * 100 / COOK_TIME).withStyle(ChatFormatting.YELLOW);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (ItemStack s : ingredients) list.add(s.save(registries));
        tag.put("Ingredients", list);
        if (!result.isEmpty()) tag.put("Result", result.save(registries));
        tag.putInt("Progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ingredients.clear();
        ListTag list = tag.getList("Ingredients", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ItemStack s = ItemStack.parseOptional(registries, list.getCompound(i));
            if (!s.isEmpty()) ingredients.add(s);
        }
        result = tag.contains("Result") ? ItemStack.parseOptional(registries, tag.getCompound("Result")) : ItemStack.EMPTY;
        progress = tag.getInt("Progress");
    }
}
