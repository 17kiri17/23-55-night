package net.harshwinter.registry;

import net.harshwinter.HarshWinter;
import net.harshwinter.entity.Boar;
import net.harshwinter.entity.Deer;
import net.harshwinter.entity.Sled;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, HarshWinter.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Deer>> DEER = ENTITIES.register("deer",
            () -> EntityType.Builder.of(Deer::new, MobCategory.CREATURE).sized(0.9F, 1.6F).clientTrackingRange(10)
                    .build("deer"));

    public static final DeferredHolder<EntityType<?>, EntityType<Boar>> BOAR = ENTITIES.register("boar",
            () -> EntityType.Builder.of(Boar::new, MobCategory.CREATURE).sized(0.9F, 0.9F).clientTrackingRange(10)
                    .build("boar"));

    public static final DeferredHolder<EntityType<?>, EntityType<net.harshwinter.entity.Bear>> BEAR = ENTITIES.register("bear",
            () -> EntityType.Builder.of(net.harshwinter.entity.Bear::new, MobCategory.CREATURE).sized(1.4F, 1.4F).clientTrackingRange(10)
                    .build("bear"));

    public static final DeferredHolder<EntityType<?>, EntityType<Sled>> SLED = ENTITIES.register("sled",
            () -> EntityType.Builder.<Sled>of(Sled::new, MobCategory.MISC).sized(1.375F, 0.5625F).clientTrackingRange(10)
                    .build("sled"));

    private ModEntities() {}
}
