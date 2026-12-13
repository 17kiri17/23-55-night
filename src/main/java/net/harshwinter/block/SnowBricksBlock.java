package net.harshwinter.block;

import com.mojang.serialization.MapCodec;
import net.harshwinter.temperature.HeatSources;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Снежные и ледяные кирпичи — для иглу и снежных укрытий. Держат тепло как снег,
 * держатся куполом (пролёт 3), но тают в оттепель или если огонь стоит вплотную.
 */
public class SnowBricksBlock extends HalfTransparentBlock {
    public static final MapCodec<SnowBricksBlock> CODEC = simpleCodec(SnowBricksBlock::new);
    /** Выше этой температуры (воздух + тепло огня рядом) кирпичи тают. */
    public static final float MELT_TEMP = 1.5F;

    public SnowBricksBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<SnowBricksBlock> codec() {
        return CODEC;
    }

    public static float localTemperature(ServerLevel level, BlockPos pos) {
        return TemperatureLogic.ambient(level, pos, 0.0F) + HeatSources.heatAround(level, Vec3.atCenterOf(pos));
    }

    public static boolean melts(float temperature) {
        return temperature > MELT_TEMP;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (melts(localTemperature(level, pos)) && random.nextInt(3) == 0) {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.DRIPPING_WATER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    6, 0.4, 0.4, 0.4, 0.0);
            if (net.harshwinter.Config.STRUCTURAL_COLLAPSE.get()) {
                net.harshwinter.disaster.Structure.untrack(level, pos);
                net.harshwinter.disaster.Structure.check(level, pos);
            }
        }
    }
}
