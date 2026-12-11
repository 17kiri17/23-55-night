package net.harshwinter.block;

import net.harshwinter.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class OilLampBlockEntity extends BlockEntity {
    /** Одного жира хватает на 10 минут. */
    public static final int FAT_FUEL = 20 * 60 * 10;
    public static final int MAX_FUEL = FAT_FUEL * 4;
    private int fuel;

    public OilLampBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.OIL_LAMP.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OilLampBlockEntity be) {
        if (!state.getValue(OilLampBlock.LIT)) return;
        be.fuel--;
        if (be.fuel % 200 == 0) be.setChanged();
        if (be.fuel <= 0) {
            be.fuel = 0;
            level.setBlock(pos, state.setValue(OilLampBlock.LIT, false), Block.UPDATE_ALL);
        }
    }

    public boolean addFuel(int ticks) {
        if (fuel >= MAX_FUEL - 200) return false;
        fuel = Math.min(MAX_FUEL, fuel + ticks);
        setChanged();
        return true;
    }

    public boolean ignite() {
        if (fuel <= 0 || level == null) return false;
        level.setBlock(worldPosition, getBlockState().setValue(OilLampBlock.LIT, true), Block.UPDATE_ALL);
        return true;
    }

    public void extinguish() {
        if (level != null) level.setBlock(worldPosition, getBlockState().setValue(OilLampBlock.LIT, false), Block.UPDATE_ALL);
    }

    public Component info() {
        if (fuel <= 0) return Component.translatable("message.harshwinter.lamp_empty").withStyle(ChatFormatting.GRAY);
        int sec = fuel / 20;
        return Component.translatable("message.harshwinter.lamp_fuel", String.format("%d:%02d", sec / 60, sec % 60))
                .withStyle(ChatFormatting.GOLD);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Fuel", fuel);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel = tag.getInt("Fuel");
    }
}
