package net.harshwinter.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MultifaceSpreader;

/** Войлочный утеплитель: обивка стены изнутри. Держит тепло и закрывает щели (сквозняки). */
public class FeltLiningBlock extends MultifaceBlock {
    public static final MapCodec<FeltLiningBlock> CODEC = simpleCodec(FeltLiningBlock::new);
    private final MultifaceSpreader spreader = new MultifaceSpreader(this);

    public FeltLiningBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<FeltLiningBlock> codec() {
        return CODEC;
    }

    @Override
    public MultifaceSpreader getSpreader() {
        return spreader;
    }
}
