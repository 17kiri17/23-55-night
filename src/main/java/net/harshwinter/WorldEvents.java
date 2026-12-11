package net.harshwinter;

import net.harshwinter.disaster.Disasters;
import net.harshwinter.disaster.Structure;
import net.harshwinter.registry.ModItems;
import net.harshwinter.survival.Clothing;
import net.harshwinter.survival.Thirst;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.List;

/** События для бедствий, прочности построек, одежды, питья из воды и оружия. */
@EventBusSubscriber(modid = HarshWinter.MODID)
public final class WorldEvents {

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) Disasters.tick(level);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) Disasters.syncTo(p);
    }

    // ---------------------------------------------------------------- постройки

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Player)) return;
        if (!Config.STRUCTURAL_COLLAPSE.get()) return;
        BlockPos pos = event.getPos();
        if (Structure.isBuildingBlock(level, pos, event.getPlacedBlock())) Structure.track(level, pos.immutable());
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Config.STRUCTURAL_COLLAPSE.get()) return;
        BlockPos pos = event.getPos().immutable();
        Structure.untrack(level, pos);
        // проверяем, когда блок уже убран
        level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> Structure.check(level, pos)));
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Config.STRUCTURAL_COLLAPSE.get()) return;
        List<BlockPos> hit = new ArrayList<>(event.getAffectedBlocks());
        level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> {
            int n = 0;
            for (BlockPos p : hit) {
                Structure.untrack(level, p);
                if (n++ < 64) Structure.check(level, p);
            }
        }));
    }

    // ---------------------------------------------------------------- вода

    /** ПКМ пустой рукой по воде или котлу с водой — попить. */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()) return;
        Player p = event.getEntity();
        BlockState s = event.getLevel().getBlockState(event.getPos());
        boolean water = s.is(Blocks.WATER_CAULDRON)
                || event.getLevel().getFluidState(event.getPos().relative(event.getFace() == null
                ? net.minecraft.core.Direction.UP : event.getFace())).is(net.minecraft.tags.FluidTags.WATER);
        if (!water) return;
        if (p instanceof ServerPlayer sp && !Thirst.drinkFromWorld(sp)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    // ---------------------------------------------------------------- одежда при смерти

    @SubscribeEvent
    public static void onPlayerDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        for (ItemStack s : Clothing.takeAll(p)) {
            event.getDrops().add(new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), s));
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        // при сохранении инвентаря (или возвращении из Энда) одежда остаётся на игроке
        Clothing.set(event.getEntity(), Clothing.get(event.getOriginal()));
    }

    // ---------------------------------------------------------------- оружие

    /** Рогатина: +50 % урона по крупному зверю. */
    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof Player p) || event.getSource().getDirectEntity() != p) return;
        if (!p.getMainHandItem().is(ModItems.BOAR_SPEAR.get())) return;
        EntityType<?> t = event.getEntity().getType();
        boolean beast = event.getEntity() instanceof net.minecraft.world.entity.animal.PolarBear
                || event.getEntity() instanceof net.harshwinter.entity.Boar || t == EntityType.HOGLIN
                || t == EntityType.WOLF || t == EntityType.RAVAGER;
        if (beast) event.setAmount(event.getAmount() * 1.5F);
    }

    // ---------------------------------------------------------------- команды

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> d = Commands.literal("disaster");
        for (Disasters.Type t : Disasters.Type.values()) {
            if (t == Disasters.Type.NONE) continue;
            d.then(Commands.literal(t.key)
                    .executes(ctx -> startDisaster(ctx.getSource(), t, 2))
                    .then(Commands.argument("power", IntegerArgumentType.integer(1, 3))
                            .executes(ctx -> startDisaster(ctx.getSource(), t, IntegerArgumentType.getInteger(ctx, "power")))));
        }
        d.then(Commands.literal("stop").executes(ctx -> {
            Disasters.stop(ctx.getSource().getServer().overworld());
            return 1;
        }));
        event.getDispatcher().register(Commands.literal("harshwinter").requires(s -> s.hasPermission(2)).then(d));
    }

    private static int startDisaster(CommandSourceStack src, Disasters.Type t, int power) {
        int seconds = switch (t) {
            case THUNDERSTORM -> 120;
            case HURRICANE -> 60;
            case EARTHQUAKE -> 15 + power * 8;
            default -> 40;
        };
        Disasters.start(src.getServer().overworld(), t, power, seconds);
        src.sendSuccess(() -> Component.translatable("disaster.harshwinter.command", Component.translatable("disaster.harshwinter.name." + t.key), power), true);
        return 1;
    }

    private WorldEvents() {}
}
