package net.harshwinter.registry;

import com.mojang.serialization.Codec;
import net.harshwinter.HarshWinter;
import net.harshwinter.temperature.TemperatureLogic;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HarshWinter.MODID);

    /** Температура тела игрока (°C). После смерти сбрасывается. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> BODY_TEMP =
            ATTACHMENT_TYPES.register("body_temp",
                    () -> AttachmentType.builder(() -> TemperatureLogic.NORMAL_BODY_TEMP).serialize(Codec.FLOAT).build());

    /** Запас воды 0..20. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> THIRST =
            ATTACHMENT_TYPES.register("thirst",
                    () -> AttachmentType.builder(() -> 20.0F).serialize(Codec.FLOAT).build());

    /** Накопленное переохлаждение 0..100 — при 100 начинается простуда. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> EXPOSURE =
            ATTACHMENT_TYPES.register("exposure",
                    () -> AttachmentType.builder(() -> 0.0F).serialize(Codec.FLOAT).build());

    /** Обморожение 0..6: каждая целая единица — минус одно сердце максимального здоровья. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> FROSTBITE =
            ATTACHMENT_TYPES.register("frostbite",
                    () -> AttachmentType.builder(() -> 0.0F).serialize(Codec.FLOAT).build());

    /** Одежда под бронёй: 5 слотов. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<java.util.List<net.minecraft.world.item.ItemStack>>> CLOTHING =
            ATTACHMENT_TYPES.register("clothing",
                    () -> AttachmentType.<java.util.List<net.minecraft.world.item.ItemStack>>builder(() -> new java.util.ArrayList<>())
                            .serialize(net.minecraft.world.item.ItemStack.OPTIONAL_CODEC.listOf())
                            .build());

    private ModAttachments() {}
}
