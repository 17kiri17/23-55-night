package net.harshwinter.registry;

import com.mojang.serialization.Codec;
import net.harshwinter.HarshWinter;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, HarshWinter.MODID);

    /** Оставшееся тепло грелки в секундах. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> HEAT =
            COMPONENTS.registerComponentType("heat",
                    builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Утепление брони: 1 — шерстяная подкладка, 2 — меховая. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> LINING =
            COMPONENTS.registerComponentType("lining",
                    builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Когда еда испортится (игровое время, тики). Холод отодвигает этот момент. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> EXPIRY =
            COMPONENTS.registerComponentType("expiry",
                    builder -> builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    /** К ботинкам привязаны снегоступы. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SNOWSHOES =
            COMPONENTS.registerComponentType("snowshoes",
                    builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** Материал одежды (кролик, шерсть, мех, волк, лиса, медведь, белый медведь...). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> CLOTH_MATERIAL =
            COMPONENTS.registerComponentType("cloth_material",
                    builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    private ModDataComponents() {}
}
