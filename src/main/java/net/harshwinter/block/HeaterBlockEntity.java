package net.harshwinter.block;

import net.harshwinter.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class HeaterBlockEntity extends BlockEntity {
    /** Максимальный запас топлива — 20 минут. */
    public static final int MAX_FUEL = 20 * 60 * 20;

    private int fuel;

    public HeaterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HEATER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HeaterBlockEntity be) {
        boolean wasLit = state.getValue(HeaterBlock.LIT);
        if (be.fuel > 0) {
            be.fuel--;
            if (be.fuel % 200 == 0) be.setChanged();
        }
        boolean lit = be.fuel > 0;
        if (lit != wasLit) {
            level.setBlock(pos, state.setValue(HeaterBlock.LIT, lit), 3);
            be.setChanged();
        }
    }

    /** @return false, если печка уже забита топливом. */
    public boolean addFuel(int ticks) {
        if (fuel >= MAX_FUEL - 100) return false;
        // печка жжёт топливо в 2 раза медленнее обычной печи
        fuel = Math.min(MAX_FUEL, fuel + ticks * 2);
        setChanged();
        if (level != null && !getBlockState().getValue(HeaterBlock.LIT)) {
            level.setBlock(worldPosition, getBlockState().setValue(HeaterBlock.LIT, true), 3);
        }
        return true;
    }

    public Component fuelMessage() {
        if (fuel <= 0) {
            return Component.translatable("message.harshwinter.heater_empty").withStyle(ChatFormatting.GRAY);
        }
        int sec = fuel / 20;
        return Component.translatable("message.harshwinter.heater_fuel",
                String.format("%d:%02d", sec / 60, sec % 60)).withStyle(ChatFormatting.GOLD);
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
