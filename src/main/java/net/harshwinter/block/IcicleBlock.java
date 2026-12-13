package net.harshwinter.block;

import com.mojang.serialization.MapCodec;
import net.harshwinter.survival.Icing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Сосулька. Растёт под краем крыши в мороз (до 3 блоков вниз), весной отрывается и падает —
 * может больно ударить. Сломанная даёт сосульку, которую можно погрызть вместо воды.
 */
public class IcicleBlock extends Block implements Fallable {
    public static final MapCodec<IcicleBlock> CODEC = simpleCodec(IcicleBlock::new);
    public static final BooleanProperty TIP = BooleanProperty.create("tip");
    public static final int MAX_LENGTH = 3;
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 16, 11);
    private static final VoxelShape TIP_SHAPE = Block.box(6, 4, 6, 10, 16, 10);

    public IcicleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TIP, true));
    }

    @Override
    public MapCodec<IcicleBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(TIP);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(TIP) ? TIP_SHAPE : SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos above = pos.above();
        BlockState s = level.getBlockState(above);
        return s.getBlock() instanceof IcicleBlock || s.isFaceSturdy(level, above, Direction.DOWN);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.UP && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        if (dir == Direction.DOWN) return state.setValue(TIP, !(neighbor.getBlock() instanceof IcicleBlock));
        return state;
    }

    /** Длина сосульки вверх от этой точки (включая её). */
    public static int length(LevelReader level, BlockPos pos) {
        int n = 0;
        BlockPos.MutableBlockPos p = pos.mutable();
        while (n < 8 && level.getBlockState(p).getBlock() instanceof IcicleBlock) {
            n++;
            p.move(Direction.UP);
        }
        return n;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Icing.tickIcicle(level, pos, state, random);
    }

    /** Оторвать сосульку и уронить её. */
    public static void drop(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof IcicleBlock)) return;
        FallingBlockEntity fb = FallingBlockEntity.fall(level, pos, s.setValue(TIP, true));
        fb.setHurtsEntities(2.0F, 12);
        fb.disableDrop();
    }

    @Override
    public void onBrokenAfterFall(Level level, BlockPos pos, FallingBlockEntity entity) {
        level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.8F, 1.3F);
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()),
                    pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.1);
        }
    }

    @Override
    public void onLand(Level level, BlockPos pos, BlockState state, BlockState replaced, FallingBlockEntity entity) {
        // упавшая сосулька разбивается о землю
        level.removeBlock(pos, false);
        onBrokenAfterFall(level, pos, entity);
    }
}
