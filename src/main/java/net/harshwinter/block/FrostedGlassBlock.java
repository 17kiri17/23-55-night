package net.harshwinter.block;

import com.mojang.serialization.MapCodec;
import net.harshwinter.survival.Icing;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Стекло, покрытое инеем. В тепле снова становится обычным стеклом. */
public class FrostedGlassBlock extends TransparentBlock {
    public static final MapCodec<FrostedGlassBlock> CODEC = simpleCodec(FrostedGlassBlock::new);

    public FrostedGlassBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<FrostedGlassBlock> codec() {
        return CODEC;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Icing.tickFrostedGlass(level, pos, state);
    }
}
