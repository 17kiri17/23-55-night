package net.harshwinter.block;

import com.mojang.serialization.MapCodec;
import net.harshwinter.survival.Icing;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Стеклянная панель, покрытая инеем. */
public class FrostedPaneBlock extends IronBarsBlock {
    public static final MapCodec<FrostedPaneBlock> CODEC = simpleCodec(FrostedPaneBlock::new);

    public FrostedPaneBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<FrostedPaneBlock> codec() {
        return CODEC;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Icing.tickFrostedGlass(level, pos, state);
    }
}
