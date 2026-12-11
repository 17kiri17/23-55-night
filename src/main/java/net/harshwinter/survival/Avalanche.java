package net.harshwinter.survival;

import net.harshwinter.blizzard.BlizzardManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Лавины в горах. На большой высоте под заснеженным склоном бег, шум и взрывы могут сорвать снег —
 * он съезжает вниз и может засыпать. После бури и в бурю опаснее. Крадись (Shift) — так безопаснее.
 */
public final class Avalanche {
    private static final int MIN_Y = 90;

    /** Раз в секунду для игрока. */
    public static void check(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator() || p.level().dimension() != Level.OVERWORLD) return;
        if (p.getBlockY() < MIN_Y || !p.level().canSeeSky(p.blockPosition().above())) return;
        float chance = 0.0015F;
        if (p.isSprinting()) chance *= 6.0F;
        if (!p.onGround()) chance *= 2.0F;
        if (p.isShiftKeyDown()) chance *= 0.2F;
        if (BlizzardManager.intensity(p.level()) > 0.3F) chance *= 3.0F;
        if (p.getRandom().nextFloat() > chance) return;
        trigger(p.serverLevel(), p.blockPosition(), p.position());
    }

    /** Сорвать снег над точкой. @return сколько блоков поехало. */
    public static int trigger(ServerLevel level, BlockPos center, Vec3 towards) {
        List<BlockPos> unstable = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dy = 2; dy <= 16; dy++) {
            for (int dx = -7; dx <= 7; dx++) {
                for (int dz = -7; dz <= 7; dz++) {
                    m.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState s = level.getBlockState(m);
                    boolean snow = s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)
                            || (s.is(Blocks.SNOW) && s.getValue(SnowLayerBlock.LAYERS) >= 4);
                    if (!snow || !level.canSeeSky(m.above())) continue;
                    // на склоне: хотя бы с одной стороны пусто
                    boolean slope = false;
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        if (level.getBlockState(m.relative(d)).isAir()) { slope = true; break; }
                    }
                    if (slope) unstable.add(m.immutable());
                }
            }
        }
        if (unstable.size() < 8) return 0;
        unstable.sort((a, b) -> Double.compare(a.distSqr(center), b.distSqr(center)));
        int n = Math.min(60, unstable.size());
        for (int i = 0; i < n; i++) {
            BlockPos pos = unstable.get(i);
            BlockState s = level.getBlockState(pos);
            if (s.is(Blocks.POWDER_SNOW)) s = Blocks.SNOW_BLOCK.defaultBlockState();
            FallingBlockEntity fb = FallingBlockEntity.fall(level, pos, s);
            Vec3 dir = towards.subtract(Vec3.atCenterOf(pos)).multiply(1, 0, 1);
            if (dir.lengthSqr() > 0.01) dir = dir.normalize();
            fb.setDeltaMovement(dir.x * 0.35, 0.05, dir.z * 0.35);
            fb.setHurtsEntities(1.0F, 6);
        }
        level.playSound(null, center, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 2.0F, 0.4F);
        level.playSound(null, center, SoundEvents.SNOW_BREAK, SoundSource.BLOCKS, 3.0F, 0.5F);
        for (ServerPlayer pl : level.players()) {
            if (pl.blockPosition().closerThan(center, 64)) {
                pl.displayClientMessage(Component.translatable("message.harshwinter.avalanche").withStyle(ChatFormatting.RED), true);
            }
        }
        return n;
    }

    private Avalanche() {}
}
