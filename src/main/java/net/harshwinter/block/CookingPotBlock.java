package net.harshwinter.block;

import com.mojang.serialization.MapCodec;
import net.harshwinter.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Котелок на треноге. Ставится НАД горящим костром или на горящую печь.
 * Ведро воды → продукты (до 6 штук) → через 20 секунд готово. Разливать — ПКМ миской.
 * Рыба → уха, мясо → рагу, 2 гриба → грибной суп, 2 пшеницы → каша, овощи → похлёбка.
 * Shift + ПКМ пустой рукой — вылить и забрать продукты обратно.
 */
public class CookingPotBlock extends BaseEntityBlock {
    public static final MapCodec<CookingPotBlock> CODEC = simpleCodec(CookingPotBlock::new);
    public static final EnumProperty<Content> CONTENT = EnumProperty.create("content", Content.class);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3, 0, 3, 13, 6, 13), Block.box(1, 0, 1, 15, 2, 15));

    public enum Content implements StringRepresentable {
        EMPTY("empty"), WATER("water"), COOKING("cooking"), SOUP("soup");
        private final String name;

        Content(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public CookingPotBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CONTENT, Content.EMPTY));
    }

    /** Есть ли под котелком огонь. */
    public static boolean heated(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (below.getBlock() instanceof CampfireBlock) return below.getValue(CampfireBlock.LIT);
        if (below.getBlock() instanceof HeaterBlock) return below.getValue(HeaterBlock.LIT);
        if (below.is(net.minecraft.world.level.block.Blocks.FIRE) || below.is(net.minecraft.world.level.block.Blocks.LAVA)) return true;
        return below.hasProperty(BlockStateProperties.LIT) && below.getValue(BlockStateProperties.LIT)
                && (below.is(net.minecraft.world.level.block.Blocks.FURNACE) || below.is(net.minecraft.world.level.block.Blocks.SMOKER));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CONTENT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CookingPotBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, ModBlockEntities.COOKING_POT.get(), CookingPotBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CookingPotBlockEntity pot)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        Content c = state.getValue(CONTENT);
        if (stack.is(Items.WATER_BUCKET) && c == Content.EMPTY) {
            if (!level.isClientSide) {
                if (!player.hasInfiniteMaterials()) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                level.setBlock(pos, state.setValue(CONTENT, Content.WATER), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(Items.BOWL) && c == Content.SOUP) {
            if (!level.isClientSide) {
                ItemStack serving = pot.takeServing();
                if (!serving.isEmpty()) {
                    if (!player.hasInfiniteMaterials()) stack.shrink(1);
                    if (!player.getInventory().add(serving)) player.drop(serving, false);
                    level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 0.8F);
                }
                if (pot.servings() <= 0) level.setBlock(pos, state.setValue(CONTENT, Content.EMPTY), Block.UPDATE_ALL);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if ((c == Content.WATER || c == Content.COOKING) && CookingPotBlockEntity.isIngredient(stack)) {
            if (!level.isClientSide && pot.addIngredient(stack.copyWithCount(1))) {
                if (!player.hasInfiniteMaterials()) stack.shrink(1);
                level.setBlock(pos, state.setValue(CONTENT, Content.COOKING), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5F, 1.2F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CookingPotBlockEntity pot)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (player.isShiftKeyDown() && state.getValue(CONTENT) != Content.EMPTY) {
                for (ItemStack s : pot.dump()) if (!player.getInventory().add(s)) player.drop(s, false);
                level.setBlock(pos, state.setValue(CONTENT, Content.EMPTY), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.8F, 1.0F);
            } else {
                player.displayClientMessage(pot.info(heated(level, pos)), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CookingPotBlockEntity pot) {
            for (ItemStack s : pot.dump()) Block.popResource(level, pos, s);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Content c = state.getValue(CONTENT);
        if (c == Content.EMPTY || !heated(level, pos)) return;
        double x = pos.getX() + 0.35 + random.nextDouble() * 0.3, z = pos.getZ() + 0.35 + random.nextDouble() * 0.3;
        if (random.nextInt(2) == 0) level.addParticle(ParticleTypes.BUBBLE_POP, x, pos.getY() + 0.42, z, 0, 0.02, 0);
        if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.CLOUD, x, pos.getY() + 0.55, z, 0, 0.03, 0);
        if (random.nextInt(30) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP,
                    SoundSource.BLOCKS, 0.6F, 1.0F, false);
        }
    }
}
