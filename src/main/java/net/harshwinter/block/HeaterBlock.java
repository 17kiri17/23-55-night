package net.harshwinter.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.harshwinter.fire.FireManager;
import net.harshwinter.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.RecipeType;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Печка-обогреватель и большая печь.
 * ПКМ топливом — загрузить дрова/уголь (печь от этого НЕ загорается).
 * Разжечь — огнивом, огненным зарядом, горящим факелом (с шансом) или лучковым сверлом.
 * ПКМ пустой рукой — сколько осталось топлива. Без топлива печь гаснет.
 */
public class HeaterBlock extends BaseEntityBlock {
    /** Мощность обогрева комнаты. Костёр — 40. */
    public static final float HEATER_POWER = 90.0F;
    public static final float GREAT_STOVE_POWER = 260.0F;

    public static final MapCodec<HeaterBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.FLOAT.fieldOf("power").forGetter(HeaterBlock::power),
            propertiesCodec()
    ).apply(i, HeaterBlock::new));

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final float power;

    public HeaterBlock(float power, Properties properties) {
        super(properties);
        this.power = power;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    public float power() {
        return power;
    }

    /** Большая печь жжёт топливо быстрее. */
    public int fuelUsePerTick() {
        return power >= GREAT_STOVE_POWER ? 2 : 1;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeaterBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, ModBlockEntities.HEATER.get(), HeaterBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof HeaterBlockEntity heater)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        // --- разжечь
        if (!state.getValue(LIT) && (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE) || stack.is(Items.TORCH))) {
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (heater.fuel() <= 0) {
                player.displayClientMessage(Component.translatable("message.harshwinter.heater_no_fuel")
                        .withStyle(ChatFormatting.YELLOW), true);
                return ItemInteractionResult.CONSUME;
            }
            boolean torch = stack.is(Items.TORCH);
            if (torch && level.random.nextFloat() > 0.5F) {
                player.displayClientMessage(Component.translatable("message.harshwinter.ignite_failed")
                        .withStyle(ChatFormatting.GRAY), true);
                return ItemInteractionResult.CONSUME;
            }
            if (FireManager.ignite(level, pos, state, player) && !player.hasInfiniteMaterials()) {
                if (stack.is(Items.FLINT_AND_STEEL)) {
                    stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND
                            ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                } else if (stack.is(Items.FIRE_CHARGE)) {
                    stack.shrink(1);
                }
            }
            return ItemInteractionResult.CONSUME;
        }

        // --- подкинуть топливо
        int burn = stack.getBurnTime(RecipeType.SMELTING);
        if (burn <= 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            if (!heater.addFuel(burn)) {
                player.displayClientMessage(Component.translatable("message.harshwinter.heater_full")
                        .withStyle(ChatFormatting.YELLOW), true);
                return ItemInteractionResult.CONSUME;
            }
            ItemStack remainder = stack.getCraftingRemainingItem();
            if (!player.hasInfiniteMaterials()) {
                stack.shrink(1);
                if (!remainder.isEmpty() && !player.getInventory().add(remainder)) player.drop(remainder, false);
            }
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6F, 0.9F);
            player.displayClientMessage(heater.fuelMessage(), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HeaterBlockEntity heater) {
            player.displayClientMessage(heater.fuelMessage(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
        if (random.nextDouble() < 0.1) {
            level.playLocalSound(x, y, z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.0F, false);
        }
        Direction dir = state.getValue(FACING);
        double off = random.nextDouble() * 0.6 - 0.3;
        double dx = dir.getAxis() == Direction.Axis.X ? dir.getStepX() * 0.52 : off;
        double dz = dir.getAxis() == Direction.Axis.Z ? dir.getStepZ() * 0.52 : off;
        double dy = random.nextDouble() * 6.0 / 16.0;
        level.addParticle(ParticleTypes.SMOKE, x + dx, y + dy, z + dz, 0, 0, 0);
        level.addParticle(ParticleTypes.FLAME, x + dx, y + dy, z + dz, 0, 0, 0);
        if (!net.harshwinter.temperature.Chimney.isVented(level, pos, state)) {
            // нет дымохода — дым валит в комнату
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.LARGE_SMOKE, x + dx * 1.2, y + 0.6, z + dz * 1.2, 0, 0.02, 0);
            }
        } else if (random.nextInt(power >= GREAT_STOVE_POWER ? 2 : 4) == 0) {
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 1.1, z, 0, 0.05, 0);
        }
    }
}
