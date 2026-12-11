package net.harshwinter.block;

import net.harshwinter.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class HeaterBlockEntity extends BlockEntity {
    /** Максимальный запас топлива — 30 минут работы маленькой печки. */
    public static final int MAX_FUEL = 20 * 60 * 30;

    private int fuel;

    public HeaterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HEATER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HeaterBlockEntity be) {
        if (!state.getValue(HeaterBlock.LIT)) return;
        int use = state.getBlock() instanceof HeaterBlock h ? h.fuelUsePerTick() : 1;
        be.fuel = Math.max(0, be.fuel - use);
        if (be.fuel % 200 == 0) be.setChanged();
        if (be.fuel <= 0) {
            level.setBlock(pos, state.setValue(HeaterBlock.LIT, false), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.0F);
            be.setChanged();
        }
    }

    public int fuel() {
        return fuel;
    }

    /** @return false, если печка уже забита топливом. */
    public boolean addFuel(int ticks) {
        if (fuel >= MAX_FUEL - 100) return false;
        // печка жжёт топливо в 2 раза медленнее обычной печи
        fuel = Math.min(MAX_FUEL, fuel + ticks * 2);
        setChanged();
        return true;
    }

    /** Разжечь. @return false, если нет топлива. */
    public boolean ignite() {
        if (fuel <= 0 || level == null) return false;
        BlockState state = getBlockState();
        if (!state.getValue(HeaterBlock.LIT)) {
            level.setBlock(worldPosition, state.setValue(HeaterBlock.LIT, true), Block.UPDATE_ALL);
        }
        setChanged();
        return true;
    }

    public Component fuelMessage() {
        boolean lit = getBlockState().getValue(HeaterBlock.LIT);
        if (fuel <= 0) {
            return Component.translatable("message.harshwinter.heater_empty").withStyle(ChatFormatting.GRAY);
        }
        int use = getBlockState().getBlock() instanceof HeaterBlock h ? h.fuelUsePerTick() : 1;
        int sec = fuel / 20 / use;
        String time = String.format("%d:%02d", sec / 60, sec % 60);
        return lit
                ? Component.translatable("message.harshwinter.heater_fuel", time).withStyle(ChatFormatting.GOLD)
                : Component.translatable("message.harshwinter.heater_unlit", time).withStyle(ChatFormatting.YELLOW);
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
