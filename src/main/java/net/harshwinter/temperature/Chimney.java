package net.harshwinter.temperature;

import net.harshwinter.block.ChimneyBlock;
import net.harshwinter.block.HeaterBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Дымоход. Печи нужна труба прямо над ней, которая выходит под открытое небо.
 * Костру в помещении нужна труба-вытяжка где-то над ним (до 10 блоков вверх) или дыра в крыше.
 * Без дымохода огонь в закрытой комнате дымит — можно угореть.
 */
public final class Chimney {
    private static final int MAX_HOOD_HEIGHT = 10;
    private static final int MAX_PIPE = 32;

    /** Нужен ли этому источнику дымоход. */
    public static boolean needsChimney(BlockState state) {
        return state.getBlock() instanceof HeaterBlock || state.getBlock() instanceof CampfireBlock;
    }

    public static boolean isVented(Level level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof HeaterBlock) {
            BlockPos above = pos.above();
            return level.getBlockState(above).getBlock() instanceof ChimneyBlock && pipeReachesSky(level, above);
        }
        if (state.getBlock() instanceof CampfireBlock) {
            BlockPos.MutableBlockPos p = pos.mutable();
            for (int i = 1; i <= MAX_HOOD_HEIGHT; i++) {
                p.move(0, 1, 0);
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof ChimneyBlock) return pipeReachesSky(level, p.immutable());
                if (!s.isAir()) return false;
                if (openSky(level, p)) return true; // прямо над костром дыра в крыше / открытое небо
            }
            return false;
        }
        return true;
    }

    /** Труба из блоков дымохода, наверху которой открытое небо. */
    private static boolean pipeReachesSky(Level level, BlockPos bottom) {
        BlockPos.MutableBlockPos p = bottom.mutable();
        for (int i = 0; i < MAX_PIPE; i++) {
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof ChimneyBlock)) {
                return s.isAir() && openSky(level, p);
            }
            p.move(0, 1, 0);
        }
        return false;
    }

    /** Над точкой нет ни одного блока до самого неба (по карте высот, не зависит от освещения). */
    private static boolean openSky(Level level, BlockPos p) {
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ());
        BlockPos.MutableBlockPos m = p.mutable();
        for (int y = p.getY(); y < top; y++) {
            BlockState s = level.getBlockState(m.setY(y));
            // барьер (невидимый потолок тестовой площадки) дыму не мешает
            if (!s.isAir() && !s.is(net.minecraft.world.level.block.Blocks.BARRIER)) return false;
        }
        return true;
    }

    private Chimney() {}
}
