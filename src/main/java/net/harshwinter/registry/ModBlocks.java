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

    public static final DeferredBlock<net.harshwinter.block.ChimneyBlock> CHIMNEY = BLOCKS.register("chimney",
            () -> new net.harshwinter.block.ChimneyBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED).strength(2.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE)));

    public static final DeferredBlock<net.harshwinter.block.ChoppingBlock> CHOPPING_BLOCK = BLOCKS.register("chopping_block",
            () -> new net.harshwinter.block.ChoppingBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).ignitedByLava()));

    public static final DeferredBlock<net.harshwinter.block.WoodpileBlock> WOODPILE = BLOCKS.register("woodpile",
            () -> new net.harshwinter.block.WoodpileBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava()));

    public static final DeferredBlock<net.harshwinter.block.OilLampBlock> OIL_LAMP = BLOCKS.register("oil_lamp",
            () -> new net.harshwinter.block.OilLampBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.5F).sound(SoundType.LANTERN).noOcclusion()
                    .lightLevel(state -> state.getValue(net.harshwinter.block.OilLampBlock.LIT) ? 15 : 0)));

    public static final DeferredBlock<net.harshwinter.block.CoolerBlock> COOLER = BLOCKS.register("cooler",
            () -> new net.harshwinter.block.CoolerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.ICE).strength(2.5F).sound(SoundType.WOOD)));

    public static final DeferredBlock<net.harshwinter.block.CookingPotBlock> COOKING_POT = BLOCKS.register("cooking_pot",
            () -> new net.harshwinter.block.CookingPotBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.METAL).noOcclusion()));

    /** Прогоревший факел (стоячий и настенный). Зажечь снова — огнивом или горящим факелом. */
    public static final DeferredBlock<TorchBlock> BURNT_TORCH = BLOCKS.register("burnt_torch",
            () -> new TorchBlock(ParticleTypes.SMOKE, BlockBehaviour.Properties.ofFullCopy(Blocks.TORCH)
                    .lightLevel(state -> 0)));
    public static final DeferredBlock<WallTorchBlock> BURNT_WALL_TORCH = BLOCKS.register("burnt_wall_torch",
            () -> new WallTorchBlock(ParticleTypes.SMOKE, BlockBehaviour.Properties.ofFullCopy(Blocks.WALL_TORCH)
                    .lightLevel(state -> 0)));

    /** Наледь: тонкая корка льда на стенах, дверях и люках. Примёрзшая дверь не открывается. */
    public static final DeferredBlock<net.harshwinter.block.RimeBlock> RIME = BLOCKS.register("rime",
            () -> new net.harshwinter.block.RimeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.ICE).strength(0.6F).sound(SoundType.GLASS).noCollission().noOcclusion()
                    .randomTicks()));

    /** Заиндевевшее стекло — окно, покрытое ледяными узорами. Оттаивает в тепле. */
    public static final DeferredBlock<net.harshwinter.block.FrostedGlassBlock> FROSTED_GLASS = BLOCKS.register("frosted_glass",
            () -> new net.harshwinter.block.FrostedGlassBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).randomTicks()));
    public static final DeferredBlock<net.harshwinter.block.FrostedPaneBlock> FROSTED_GLASS_PANE = BLOCKS.register("frosted_glass_pane",
            () -> new net.harshwinter.block.FrostedPaneBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS_PANE).randomTicks()));

    /** Сосулька: висит под краем крыши, весной падает. */
    public static final DeferredBlock<net.harshwinter.block.IcicleBlock> ICICLE = BLOCKS.register("icicle",
            () -> new net.harshwinter.block.IcicleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.ICE).strength(0.3F).sound(SoundType.GLASS).noCollission().noOcclusion()
                    .randomTicks().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

    /** Войлочный утеплитель: обивка стен изнутри. */
    public static final DeferredBlock<net.harshwinter.block.FeltLiningBlock> FELT_LINING = BLOCKS.register("felt_lining",
            () -> new net.harshwinter.block.FeltLiningBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN).strength(0.3F).sound(SoundType.WOOL).noCollission()
                    .ignitedByLava()));

    /** Снежные кирпичи: для иглу. Тают в тепле. */
    public static final DeferredBlock<net.harshwinter.block.SnowBricksBlock> SNOW_BRICKS = BLOCKS.register("snow_bricks",
            () -> new net.harshwinter.block.SnowBricksBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW).strength(0.6F).sound(SoundType.SNOW).randomTicks()));

    /** Ледяные кирпичи: прозрачные, для окон иглу. Тают в тепле. */
    public static final DeferredBlock<net.harshwinter.block.SnowBricksBlock> ICE_BRICKS = BLOCKS.register("ice_bricks",
            () -> new net.harshwinter.block.SnowBricksBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.ICE).strength(0.8F).sound(SoundType.GLASS).friction(0.98F).noOcclusion()
                    .randomTicks().isValidSpawn((s, l, p, e) -> false).isRedstoneConductor((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));

    private ModBlocks() {}
}
