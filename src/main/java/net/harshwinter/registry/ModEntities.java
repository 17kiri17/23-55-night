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

    public static final DeferredHolder<EntityType<?>, EntityType<net.harshwinter.weapon.ThrownSpear>> SPEAR = ENTITIES.register("spear",
            () -> EntityType.Builder.<net.harshwinter.weapon.ThrownSpear>of(net.harshwinter.weapon.ThrownSpear::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(20).build("spear"));

    public static final DeferredHolder<EntityType<?>, EntityType<net.harshwinter.weapon.Projectiles.Pebble>> PEBBLE = ENTITIES.register("pebble",
            () -> EntityType.Builder.<net.harshwinter.weapon.Projectiles.Pebble>of(net.harshwinter.weapon.Projectiles.Pebble::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build("pebble"));

    public static final DeferredHolder<EntityType<?>, EntityType<net.harshwinter.weapon.Projectiles.Bola>> BOLA = ENTITIES.register("bola",
            () -> EntityType.Builder.<net.harshwinter.weapon.Projectiles.Bola>of(net.harshwinter.weapon.Projectiles.Bola::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).clientTrackingRange(4).updateInterval(10).build("bola"));

    private ModEntities() {}
}
