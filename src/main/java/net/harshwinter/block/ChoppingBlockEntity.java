package net.harshwinter.block;

import net.harshwinter.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ChoppingBlockEntity extends BlockEntity {
    private ItemStack log = ItemStack.EMPTY;

    public ChoppingBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHOPPING_BLOCK.get(), pos, state);
    }

    public void setLog(ItemStack stack) {
        log = stack;
        setChanged();
    }

    public ItemStack takeLog() {
        ItemStack out = log;
        log = ItemStack.EMPTY;
        setChanged();
        return out;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!log.isEmpty()) tag.put("Log", log.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        log = tag.contains("Log") ? ItemStack.parseOptional(registries, tag.getCompound("Log")) : ItemStack.EMPTY;
    }
}
