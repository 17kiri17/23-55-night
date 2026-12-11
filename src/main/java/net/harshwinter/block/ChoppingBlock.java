package net.harshwinter.block;

import com.mojang.serialization.MapCodec;
import net.harshwinter.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Колода для рубки дров. ПКМ бревном — положить, ПКМ топором — расколоть на 4 полена.
 * Поленья горят намного дольше целых брёвен.
 */
public class ChoppingBlock extends BaseEntityBlock {
    public static final MapCodec<ChoppingBlock> CODEC = simpleCodec(ChoppingBlock::new);
    public static final BooleanProperty HAS_LOG = BooleanProperty.create("has_log");
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 10, 15);
    private static final VoxelShape SHAPE_LOG = Block.box(1, 0, 1, 15, 20, 15);
    public static final int FIREWOOD_PER_LOG = 4;

    public ChoppingBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HAS_LOG, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HAS_LOG);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(HAS_LOG) ? SHAPE_LOG : SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChoppingBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ChoppingBlockEntity be)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        // положить бревно
        if (!state.getValue(HAS_LOG) && stack.is(ItemTags.LOGS)) {
            if (!level.isClientSide) {
                be.setLog(stack.copyWithCount(1));
                if (!player.hasInfiniteMaterials()) stack.shrink(1);
                level.setBlock(pos, state.setValue(HAS_LOG, true), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        // расколоть топором
        if (state.getValue(HAS_LOG) && stack.getItem() instanceof AxeItem) {
            if (!level.isClientSide) {
                ItemStack log = be.takeLog();
                level.setBlock(pos, state.setValue(HAS_LOG, false), Block.UPDATE_ALL);
                Block.popResource(level, pos.above(), new ItemStack(ModItems.FIREWOOD.get(), FIREWOOD_PER_LOG));
                if (level.random.nextInt(3) == 0) {
                    Block.popResource(level, pos.above(), new ItemStack(net.minecraft.world.item.Items.STICK));
                }
                stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                level.playSound(null, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 1.0F, 0.8F);
                level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
                BlockState particle = log.getItem() instanceof BlockItem bi ? bi.getBlock().defaultBlockState()
                        : Blocks.OAK_LOG.defaultBlockState();
                ((ServerLevel) level).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, particle),
                        pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 20, 0.25, 0.2, 0.25, 0.1);
                player.causeFoodExhaustion(0.3F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!state.getValue(HAS_LOG)) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ChoppingBlockEntity be) {
            ItemStack log = be.takeLog();
            if (!player.getInventory().add(log)) player.drop(log, false);
            level.setBlock(pos, state.setValue(HAS_LOG, false), Block.UPDATE_ALL);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ChoppingBlockEntity be) {
            ItemStack log = be.takeLog();
            if (!log.isEmpty()) Block.popResource(level, pos, log);
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
