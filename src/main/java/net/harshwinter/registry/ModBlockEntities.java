package net.harshwinter.registry;

import net.harshwinter.HarshWinter;
import net.harshwinter.block.DryingRackBlockEntity;
import net.harshwinter.block.HeaterBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HarshWinter.MODID);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeaterBlockEntity>> HEATER =
            BLOCK_ENTITIES.register("heater", () -> BlockEntityType.Builder.of(HeaterBlockEntity::new,
                    ModBlocks.HEATER.get(), ModBlocks.GREAT_STOVE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DryingRackBlockEntity>> DRYING_RACK =
            BLOCK_ENTITIES.register("drying_rack", () -> BlockEntityType.Builder.of(DryingRackBlockEntity::new,
                    ModBlocks.DRYING_RACK.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<net.harshwinter.block.ChoppingBlockEntity>> CHOPPING_BLOCK =
            BLOCK_ENTITIES.register("chopping_block", () -> BlockEntityType.Builder.of(net.harshwinter.block.ChoppingBlockEntity::new,
                    ModBlocks.CHOPPING_BLOCK.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<net.harshwinter.block.WoodpileBlockEntity>> WOODPILE =
            BLOCK_ENTITIES.register("woodpile", () -> BlockEntityType.Builder.of(net.harshwinter.block.WoodpileBlockEntity::new,
                    ModBlocks.WOODPILE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<net.harshwinter.block.OilLampBlockEntity>> OIL_LAMP =
            BLOCK_ENTITIES.register("oil_lamp", () -> BlockEntityType.Builder.of(net.harshwinter.block.OilLampBlockEntity::new,
                    ModBlocks.OIL_LAMP.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<net.harshwinter.block.CoolerBlockEntity>> COOLER =
            BLOCK_ENTITIES.register("cooler", () -> BlockEntityType.Builder.of(net.harshwinter.block.CoolerBlockEntity::new,
                    ModBlocks.COOLER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<net.harshwinter.block.CookingPotBlockEntity>> COOKING_POT =
            BLOCK_ENTITIES.register("cooking_pot", () -> BlockEntityType.Builder.of(net.harshwinter.block.CookingPotBlockEntity::new,
                    ModBlocks.COOKING_POT.get()).build(null));

    private ModBlockEntities() {}
}
