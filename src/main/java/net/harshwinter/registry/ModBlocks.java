package net.harshwinter.registry;

import net.harshwinter.HarshWinter;
import net.harshwinter.block.DryingRackBlock;
import net.harshwinter.block.HeaterBlock;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HarshWinter.MODID);

    /** Печка-обогреватель: для небольших комнат. */
    public static final DeferredBlock<HeaterBlock> HEATER = BLOCKS.register("heater",
            () -> new HeaterBlock(HeaterBlock.HEATER_POWER, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(3.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE)
                    .lightLevel(state -> state.getValue(HeaterBlock.LIT) ? 13 : 0)));

    /** Большая печь: прогревает целый дом или зал. */
    public static final DeferredBlock<HeaterBlock> GREAT_STOVE = BLOCKS.register("great_stove",
            () -> new HeaterBlock(HeaterBlock.GREAT_STOVE_POWER, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(5.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE)
                    .lightLevel(state -> state.getValue(HeaterBlock.LIT) ? 15 : 0)));

    /** Сушилка для шкур. */
    public static final DeferredBlock<DryingRackBlock> DRYING_RACK = BLOCKS.register("drying_rack",
            () -> new DryingRackBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(1.5F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .ignitedByLava()));

    /** Прогоревший факел (стоячий и настенный). Зажечь снова — огнивом или горящим факелом. */
    public static final DeferredBlock<TorchBlock> BURNT_TORCH = BLOCKS.register("burnt_torch",
            () -> new TorchBlock(ParticleTypes.SMOKE, BlockBehaviour.Properties.ofFullCopy(Blocks.TORCH)
                    .lightLevel(state -> 0)));
    public static final DeferredBlock<WallTorchBlock> BURNT_WALL_TORCH = BLOCKS.register("burnt_wall_torch",
            () -> new WallTorchBlock(ParticleTypes.SMOKE, BlockBehaviour.Properties.ofFullCopy(Blocks.WALL_TORCH)
                    .lightLevel(state -> 0)));

    private ModBlocks() {}
}
