package net.harshwinter.block;

import com.mojang.serialization.MapCodec;
import net.harshwinter.survival.Icing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MultifaceSpreader;
import net.minecraft.world.level.block.state.BlockState;

/** Наледь: корка льда на гранях соседних блоков (как светящийся лишайник, только изо льда). */
public class RimeBlock extends MultifaceBlock {
    public static final MapCodec<RimeBlock> CODEC = simpleCodec(RimeBlock::new);
    private final MultifaceSpreader spreader = new MultifaceSpreader(this);

    public RimeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<RimeBlock> codec() {
        return CODEC;
    }

    @Override
    public MultifaceSpreader getSpreader() {
        return spreader;
    }

    /** Может ли наледь держаться на этом блоке со стороны dir (dir — от наледи к блоку). */
    public static boolean canHold(BlockGetter level, BlockPos support, Direction dir) {
        BlockState s = level.getBlockState(support);
        if (s.isAir() || s.getBlock() instanceof RimeBlock || !s.getFluidState().isEmpty()) return false;
        if (s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS) || s.is(BlockTags.FENCE_GATES)
                || s.getBlock() instanceof IronBarsBlock) return true;
        return Block.isFaceFull(s.getCollisionShape(level, support), dir.getOpposite());
    }

    public static boolean hasAny(BlockState state) {
        for (Direction d : Direction.values()) if (hasFace(state, d)) return true;
        return false;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        boolean any = false;
        for (Direction d : Direction.values()) {
            if (!hasFace(state, d)) continue;
            if (!canHold(level, pos.relative(d), d)) return false;
            any = true;
        }
        return any;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (hasFace(state, dir) && !canHold(level, neighborPos, dir)) state = state.setValue(getFaceProperty(dir), false);
        return hasAny(state) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Icing.tickRime(level, pos, state, random);
    }
}
