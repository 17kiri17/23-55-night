package net.harshwinter.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Пешня: ПКМ по льду над водой — пробить лунку для подлёдной рыбалки.
 * В лунке (вода, окружённая льдом) клюёт лучше и иногда попадается двойной улов.
 */
public class IcePickItem extends Item {
    public IcePickItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.FROSTED_ICE))) return InteractionResult.PASS;
        if (!level.getBlockState(pos.below()).getFluidState().isSource()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
            ((ServerLevel) level).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                    pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 20, 0.3, 0.1, 0.3, 0.1);
            Player p = ctx.getPlayer();
            if (p != null) ctx.getItemInHand().hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
