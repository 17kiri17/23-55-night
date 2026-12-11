package net.harshwinter;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.registry.ModAttachments;
import net.harshwinter.registry.ModEffects;
import net.harshwinter.registry.ModItems;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = HarshWinter.MODID)
public final class ModEvents {

    // ---------------------------------------------------------------- тики

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            TemperatureLogic.update(player);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            BlizzardManager.tick(level);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) BlizzardManager.syncTo(player);
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) BlizzardManager.syncTo(player);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.setData(ModAttachments.BODY_TEMP, TemperatureLogic.NORMAL_BODY_TEMP);
            BlizzardManager.syncTo(player);
        }
    }

    // ---------------------------------------------------------------- еда и добыча

    /** Горячие супы из ванильной игры тоже немного согревают. */
    @SubscribeEvent
    public static void onFinishUsing(LivingEntityUseItemEvent.Finish event) {
        ItemStack stack = event.getItem();
        if (stack.is(Items.MUSHROOM_STEW) || stack.is(Items.RABBIT_STEW)
                || stack.is(Items.BEETROOT_SOUP) || stack.is(Items.SUSPICIOUS_STEW)) {
            event.getEntity().addEffect(new MobEffectInstance(ModEffects.WARMTH, 20 * 90, 0));
        }
    }

    /** Волки, лисы и белые медведи роняют мех. */
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        Entity e = event.getEntity();
        if (e.level().isClientSide) return;
        int count = 0;
        EntityType<?> type = e.getType();
        if (type == EntityType.WOLF || type == EntityType.FOX) count = 1 + e.level().random.nextInt(2);
        else if (type == EntityType.POLAR_BEAR) count = 2 + e.level().random.nextInt(3);
        if (count > 0) {
            event.getDrops().add(new ItemEntity(e.level(), e.getX(), e.getY(), e.getZ(),
                    new ItemStack(ModItems.FUR.get(), count)));
        }
    }

    // ---------------------------------------------------------------- команды

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("harshwinter")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("blizzard")
                        .then(Commands.literal("start")
                                .executes(ctx -> startBlizzard(ctx.getSource(), 300))
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(70, 36000))
                                        .executes(ctx -> startBlizzard(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "seconds")))))
                        .then(Commands.literal("stop").executes(ctx -> {
                            BlizzardManager.stop(ctx.getSource().getServer().overworld());
                            ctx.getSource().sendSuccess(() -> Component.translatable("command.harshwinter.blizzard_stop"), true);
                            return 1;
                        })))
                .then(Commands.literal("temp")
                        .executes(ctx -> showTemp(ctx.getSource()))
                        .then(Commands.literal("set")
                                .then(Commands.argument("value", FloatArgumentType.floatArg(28, 37))
                                        .executes(ctx -> {
                                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                                            p.setData(ModAttachments.BODY_TEMP, FloatArgumentType.getFloat(ctx, "value"));
                                            return showTemp(ctx.getSource());
                                        })))));
    }

    private static int startBlizzard(CommandSourceStack src, int seconds) {
        BlizzardManager.start(src.getServer().overworld(), seconds * 20);
        src.sendSuccess(() -> Component.translatable("command.harshwinter.blizzard_start", seconds), true);
        return 1;
    }

    private static int showTemp(CommandSourceStack src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        TemperatureLogic.Snapshot s = TemperatureLogic.compute(p);
        src.sendSuccess(() -> Component.translatable("command.harshwinter.temp",
                String.format("%.1f", s.body()),
                String.format("%.1f", s.ambient()),
                String.format("%.1f", s.feelsLike()),
                String.format("%.1f", s.armor()),
                String.format("%.1f", s.heat()),
                String.format("%.1f", s.drinks() + s.bottle()),
                Math.round(s.shelter().quality() * 100),
                Component.translatable("material.harshwinter." + s.shelter().material().key)), false);
        return 1;
    }

    private ModEvents() {}
}
