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

public class CoolerBlockEntity extends BlockEntity {
    public static final int MAX_COLD = 20 * 60 * 60;
    private int cold;

    public CoolerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COOLER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CoolerBlockEntity be) {
        boolean active = be.cold > 0;
        if (active) {
            // в жару лёд тает быстрее
            float t = net.harshwinter.temperature.TemperatureLogic.baseTemperature(level, pos);
            be.cold -= t > 25.0F ? 2 : 1;
            if (be.cold % 200 == 0) be.setChanged();
        }
        boolean now = be.cold > 0;
        if (now != state.getValue(CoolerBlock.LIT)) {
            level.setBlock(pos, state.setValue(CoolerBlock.LIT, now), Block.UPDATE_ALL);
            be.setChanged();
        }
    }

    public boolean addCold(int ticks) {
        if (cold >= MAX_COLD - 100) return false;
        cold = Math.min(MAX_COLD, cold + ticks);
        setChanged();
        return true;
    }

    public int cold() {
        return cold;
    }

    public Component info() {
        if (cold <= 0) return Component.translatable("message.harshwinter.cooler_empty").withStyle(ChatFormatting.GRAY);
        int sec = cold / 20;
        return Component.translatable("message.harshwinter.cooler_left", String.format("%d:%02d", sec / 60, sec % 60))
                .withStyle(ChatFormatting.AQUA);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Cold", cold);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cold = tag.getInt("Cold");
    }
}
