package net.harshwinter.block;

import com.mojang.serialization.MapCodec;
import net.harshwinter.registry.ModBlockEntities;
import net.harshwinter.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Сушилка: повесь сырую шкуру (ПКМ) — со временем она превратится в кожу,
 * а шкура с мехом — в мех. Сушится быстрее у огня, под дождём и в бурю на улице не сохнет.
 */
public class DryingRackBlock extends BaseEntityBlock {
    public static final MapCodec<DryingRackBlock> CODEC = simpleCodec(DryingRackBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Content> CONTENT = EnumProperty.create("content", Content.class);

    public static final net.minecraft.tags.TagKey<Item> JERKY_MEAT = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, net.harshwinter.HarshWinter.id("jerky_meat"));

    private static final VoxelShape SHAPE_NS = Block.box(0, 0, 6, 16, 16, 10);
    private static final VoxelShape SHAPE_EW = Block.box(6, 0, 0, 10, 16, 16);

    public enum Content implements StringRepresentable {
        EMPTY("empty"), RAW_HIDE("raw_hide"), RAW_PELT("raw_pelt"), LEATHER("leather"), FUR("fur"),
        RAW_MEAT("raw_meat"), JERKY("jerky");

        private final String name;

        Content(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public boolean isRaw() {
            return this == RAW_HIDE || this == RAW_PELT || this == RAW_MEAT;
        }

        public Content dried() {
            return this == RAW_HIDE ? LEATHER : this == RAW_PELT ? FUR : this == RAW_MEAT ? JERKY : this;
        }

        public ItemStack stack() {
            Item item = switch (this) {
                case RAW_HIDE -> ModItems.RAW_HIDE.get();
                case RAW_PELT -> ModItems.RAW_PELT.get();
                case LEATHER -> Items.LEATHER;
                case FUR -> ModItems.FUR.get();
                case RAW_MEAT -> Items.BEEF;
                case JERKY -> ModItems.JERKY.get();
                case EMPTY -> Items.AIR;
            };
            return new ItemStack(item);
        }
    }

    public DryingRackBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CONTENT, Content.EMPTY));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CONTENT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE_NS : SHAPE_EW;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DryingRackBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, ModBlockEntities.DRYING_RACK.get(), DryingRackBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(CONTENT) != Content.EMPTY) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        Content c = stack.is(ModItems.RAW_HIDE.get()) ? Content.RAW_HIDE
                : stack.is(ModItems.RAW_PELT.get()) ? Content.RAW_PELT
                : stack.is(JERKY_MEAT) ? Content.RAW_MEAT : null;
        if (c == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(CONTENT, c), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof DryingRackBlockEntity be) be.reset(stack.copyWithCount(1));
            if (!player.hasInfiniteMaterials()) stack.shrink(1);
            level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        Content c = state.getValue(CONTENT);
        if (c == Content.EMPTY) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (c.isRaw() && level.getBlockEntity(pos) instanceof DryingRackBlockEntity be && !player.isShiftKeyDown()) {
                player.displayClientMessage(be.progressMessage(), true);
                return InteractionResult.SUCCESS;
            }
            ItemStack out = c.stack();
            if (c == Content.RAW_MEAT && level.getBlockEntity(pos) instanceof DryingRackBlockEntity be) out = be.held();
            if (!player.getInventory().add(out)) player.drop(out, false);
            level.setBlock(pos, state.setValue(CONTENT, Content.EMPTY), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 1.0F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) {
            Content c = state.getValue(CONTENT);
            if (c != Content.EMPTY && !level.isClientSide) {
                ItemStack drop = c == Content.RAW_MEAT && level.getBlockEntity(pos) instanceof DryingRackBlockEntity be
                        ? be.held() : c.stack();
                Block.popResource(level, pos, drop);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
