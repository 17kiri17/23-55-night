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

    /** Температура тела игрока (°C). Сохраняется в мире, после смерти сбрасывается. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> BODY_TEMP =
            ATTACHMENT_TYPES.register("body_temp",
                    () -> AttachmentType.builder(() -> TemperatureLogic.NORMAL_BODY_TEMP)
                            .serialize(Codec.FLOAT)
                            .build());

    private ModAttachments() {}
}
