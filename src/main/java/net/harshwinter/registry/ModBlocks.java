package net.harshwinter.registry;

import net.harshwinter.HarshWinter;
import net.harshwinter.block.HeaterBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HarshWinter.MODID);

    public static final DeferredBlock<HeaterBlock> HEATER = BLOCKS.register("heater",
            () -> new HeaterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(3.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE)
                    .lightLevel(state -> state.getValue(HeaterBlock.LIT) ? 13 : 0)));

    private ModBlocks() {}
}
