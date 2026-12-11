package net.harshwinter.block;

import net.harshwinter.fire.FireManager;
import net.harshwinter.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class WoodpileBlockEntity extends BlockEntity {
    /** Сколько горит полено в печи (тиков). */
    public static final int FIREWOOD_BURN = 600;
    private int count;

    public WoodpileBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WOODPILE.get(), pos, state);
    }

    public int add(int n) {
        int added = Math.min(n, WoodpileBlock.CAPACITY - count);
        if (added > 0) {
            count += added;
            changed();
        }
        return added;
    }

    public int take(int n) {
        int took = Math.min(n, count);
        if (took > 0) {
            count -= took;
            changed();
        }
        return took;
    }

    public Component info() {
        return WoodpileBlock.infoText(count);
    }

    private void changed() {
        setChanged();
        if (level != null) {
            int lvl = count == 0 ? 0 : Mth.clamp((int) Math.ceil(count / 16.0), 1, 4);
            BlockState state = getBlockState();
            if (state.getValue(WoodpileBlock.LEVEL) != lvl) {
                level.setBlock(worldPosition, state.setValue(WoodpileBlock.LEVEL, lvl), Block.UPDATE_ALL);
            }
        }
    }

    /** Раз в 5 секунд подкидывает поленья в соседние печи и костры. */
    public static void serverTick(Level level, BlockPos pos, BlockState state, WoodpileBlockEntity be) {
        if (be.count <= 0 || level.getGameTime() % 100 != 0) return;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (be.count <= 0) return;
            if (p.equals(pos)) continue;
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof HeaterBlock && level.getBlockEntity(p) instanceof HeaterBlockEntity heater) {
                if (heater.fuel() < HeaterBlockEntity.MAX_FUEL - FIREWOOD_BURN * 4 && heater.addFuel(FIREWOOD_BURN)) {
                    be.take(1);
                }
            } else if (s.getBlock() instanceof CampfireBlock && level instanceof ServerLevel server) {
                if (FireManager.campfireFuel(server, p.immutable()) < 20 * 120
                        && FireManager.addCampfireFuel(server, p.immutable(), FIREWOOD_BURN * FireManager.CAMPFIRE_FUEL_FACTOR)) {
                    be.take(1);
                }
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Count", count);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        count = tag.getInt("Count");
    }
}
