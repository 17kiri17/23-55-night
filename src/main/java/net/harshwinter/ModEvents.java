package net.harshwinter;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.blizzard.Severity;
import net.harshwinter.farming.CropClimate;
import net.harshwinter.fire.FireManager;
import net.harshwinter.item.KnifeItem;
import net.harshwinter.registry.ModAttachments;
import net.harshwinter.registry.ModBlocks;
import net.harshwinter.registry.ModEffects;
import net.harshwinter.registry.ModItems;
import net.harshwinter.temperature.Seasons;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = HarshWinter.MODID)
public final class ModEvents {

    private static final TagKey<Item> WARM_FOOD = TagKey.create(Registries.ITEM, HarshWinter.id("warm_food"));

    // ================================================================ тики

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            TemperatureLogic.update(player);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.dimension() == Level.OVERWORLD) BlizzardManager.tick(level);
        if (level.getGameTime() % 20 == 0) FireManager.tick(level);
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

    // ================================================================ еда

    /** Супы, жареное мясо, рыба и печёная картошка немного согревают. */
    @SubscribeEvent
    public static void onFinishUsing(LivingEntityUseItemEvent.Finish event) {
        ItemStack stack = event.getItem();
        if (stack.is(Items.MUSHROOM_STEW) || stack.is(Items.RABBIT_STEW)
                || stack.is(Items.BEETROOT_SOUP) || stack.is(Items.SUSPICIOUS_STEW)) {
            event.getEntity().addEffect(new MobEffectInstance(ModEffects.WARMTH, 20 * 90, 0));
        } else if (stack.is(WARM_FOOD)) {
            MobEffectInstance cur = event.getEntity().getEffect(ModEffects.WARMTH);
            if (cur == null || cur.getDuration() < 20 * 40) {
                event.getEntity().addEffect(new MobEffectInstance(ModEffects.WARMTH, 20 * 40, 0));
            }
        }
    }

    // ================================================================ охота

    private static int peltCount(EntityType<?> t, net.minecraft.util.RandomSource r) {
        if (t == EntityType.POLAR_BEAR) return 2 + r.nextInt(2);
        if (t == EntityType.WOLF || t == EntityType.FOX || t == EntityType.SHEEP
                || t == EntityType.GOAT || t == EntityType.LLAMA || t == EntityType.TRADER_LLAMA) return 1;
        return 0;
    }

    private static int hideCount(EntityType<?> t, net.minecraft.util.RandomSource r) {
        if (t == EntityType.COW || t == EntityType.MOOSHROOM || t == EntityType.HORSE
                || t == EntityType.DONKEY || t == EntityType.MULE || t == EntityType.HOGLIN) return 1 + r.nextInt(2);
        if (t == EntityType.CAMEL) return 2 + r.nextInt(2);
        if (t == EntityType.PIG) return r.nextInt(2);
        return 0;
    }

    /** Разделка: ножом из животных получаются сырые шкуры. Без ножа кожи и меха не будет. */
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        Entity e = event.getEntity();
        if (e.level().isClientSide || !Config.KNIFE_FOR_HIDES.get()) return;
        EntityType<?> type = e.getType();
        var r = e.level().random;
        int hides = hideCount(type, r);
        int pelts = peltCount(type, r);
        if (hides == 0 && pelts == 0 && type != EntityType.COW && type != EntityType.HORSE) return;

        // ванильная кожа больше не падает — только через нож и сушку
        event.getDrops().removeIf(item -> item.getItem().is(Items.LEATHER));

        if (!(event.getSource().getEntity() instanceof Player player)) return;
        ItemStack knife = player.getMainHandItem();
        if (!(knife.getItem() instanceof KnifeItem)) return;

        if (hides > 0) drop(event, e, new ItemStack(ModItems.RAW_HIDE.get(), hides));
        if (pelts > 0) {
            var peltItem = type == EntityType.WOLF ? ModItems.RAW_WOLF_PELT.get()
                    : type == EntityType.FOX ? ModItems.RAW_FOX_PELT.get()
                    : type == EntityType.POLAR_BEAR ? ModItems.RAW_POLAR_PELT.get()
                    : ModItems.RAW_PELT.get();
            drop(event, e, new ItemStack(peltItem, pelts));
        }
        if (hides + pelts > 0) knife.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
    }

    private static void drop(LivingDropsEvent event, Entity e, ItemStack stack) {
        event.getDrops().add(new ItemEntity(e.level(), e.getX(), e.getY(), e.getZ(), stack));
    }

    // ================================================================ урожай

    @SubscribeEvent
    public static void onCropGrow(CropGrowEvent.Pre event) {
        if (!Config.SEASONAL_CROPS.get() || !(event.getLevel() instanceof Level level) || level.isClientSide) return;
        BlockPos pos = event.getPos();
        BlockState state = event.getState();
        CropClimate.Info info = CropClimate.evaluate(level, pos, state);
        switch (info.verdict()) {
            case GROW -> {}
            case SLOW -> {
                if (level.random.nextBoolean()) event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
            }
            case FROST -> {
                event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
                if (level.random.nextInt(3) == 0) CropClimate.applyFrost(level, pos, state);
            }
            default -> event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
        }
    }

    // ================================================================ огонь

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Player)) return;
        BlockState placed = event.getPlacedBlock();
        BlockPos pos = event.getPos().immutable();
        if (FireManager.isCampfire(placed) && Config.CAMPFIRE_FUEL.get()) {
            FireManager.trackNewCampfire(level, pos);
            // Костёр ставится потухшим — его нужно разжечь
            var server = level.getServer();
            server.tell(new net.minecraft.server.TickTask(server.getTickCount(), () -> {
                BlockState now = level.getBlockState(pos);
                if (FireManager.isCampfire(now) && now.getValue(CampfireBlock.LIT)) {
                    level.setBlock(pos, now.setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
                }
            }));
        } else if (FireManager.isLitTorchBlock(placed)) {
            FireManager.trackTorch(level, pos);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        InteractionHand hand = event.getHand();

        // --- термометр по растению: подойдут ли условия для роста
        if (stack.is(ModItems.THERMOMETER.get()) && state.getBlock() instanceof BonemealableBlock) {
            if (!level.isClientSide) {
                player.displayClientMessage(CropClimate.describe(CropClimate.evaluate(level, pos, state)), true);
            }
            cancel(event);
            return;
        }

        // --- прогоревший факел
        if (state.is(ModBlocks.BURNT_TORCH.get()) || state.is(ModBlocks.BURNT_WALL_TORCH.get())) {
            if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE) || stack.is(Items.TORCH)) {
                if (!level.isClientSide && FireManager.ignite(level, pos, state, player) && !player.hasInfiniteMaterials()) {
                    if (stack.is(Items.FLINT_AND_STEEL)) stack.hurtAndBreak(1, player, slot(hand));
                    else if (stack.is(Items.FIRE_CHARGE)) stack.shrink(1);
                }
                cancel(event);
            }
            return;
        }

        if (!FireManager.isCampfire(state) || !Config.CAMPFIRE_FUEL.get()) return;
        boolean lit = state.getValue(CampfireBlock.LIT);

        // --- сколько топлива (Shift + ПКМ пустой рукой)
        if (stack.isEmpty() && player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND) {
            if (level instanceof ServerLevel server) {
                player.displayClientMessage(FireManager.campfireInfo(FireManager.campfireFuel(server, pos), lit), true);
            }
            cancel(event);
            return;
        }

        // --- поджечь горящим факелом (не всегда получается)
        if (stack.is(Items.TORCH) && !lit) {
            if (level instanceof ServerLevel server) {
                if (server.random.nextFloat() < FireManager.ignitionChance(server, pos, 0.5F)) {
                    FireManager.ignite(server, pos, state, player);
                } else {
                    player.displayClientMessage(Component.translatable("message.harshwinter.ignite_failed")
                            .withStyle(ChatFormatting.GRAY), true);
                }
            }
            cancel(event);
            return;
        }

        // --- огниво / огненный заряд: зажжёт сама игра, а мы дадим «щепки» на первую минуту
        if ((stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) && !lit) {
            if (level instanceof ServerLevel server && FireManager.campfireFuel(server, pos) < FireManager.KINDLING) {
                FireManager.addCampfireFuel(server, pos, FireManager.KINDLING - FireManager.campfireFuel(server, pos));
            }
            return;
        }

        // --- подкинуть дров
        int burn = stack.getBurnTime(RecipeType.SMELTING);
        if (burn <= 0) return;
        boolean cookable = level.getRecipeManager()
                .getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(stack), level).isPresent();
        if (cookable) return;
        if (level instanceof ServerLevel server) {
            if (FireManager.addCampfireFuel(server, pos, burn * FireManager.CAMPFIRE_FUEL_FACTOR)) {
                if (!player.hasInfiniteMaterials()) stack.shrink(1);
                server.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
                player.displayClientMessage(FireManager.campfireInfo(FireManager.campfireFuel(server, pos), lit), true);
            } else {
                player.displayClientMessage(Component.translatable("message.harshwinter.campfire_full")
                        .withStyle(ChatFormatting.YELLOW), true);
            }
        }
        cancel(event);
    }

    private static EquipmentSlot slot(InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
    }

    private static void cancel(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    // ================================================================ команды

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> start = Commands.literal("start")
                .executes(ctx -> startBlizzard(ctx.getSource(), Severity.STRONG, 300));
        for (Severity s : Severity.values()) {
            start.then(Commands.literal(s.key)
                    .executes(ctx -> startBlizzard(ctx.getSource(), s, 300))
                    .then(Commands.argument("seconds", IntegerArgumentType.integer(70, 36000))
                            .executes(ctx -> startBlizzard(ctx.getSource(), s,
                                    IntegerArgumentType.getInteger(ctx, "seconds")))));
        }

        LiteralArgumentBuilder<CommandSourceStack> seasonSet = Commands.literal("set");
        for (Seasons.Season season : Seasons.Season.values()) {
            seasonSet.then(Commands.literal(season.key).executes(ctx -> setSeason(ctx.getSource(), season)));
        }

        event.getDispatcher().register(Commands.literal("harshwinter")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("blizzard")
                        .then(start)
                        .then(Commands.literal("stop").executes(ctx -> {
                            BlizzardManager.stop(ctx.getSource().getServer().overworld());
                            ctx.getSource().sendSuccess(() -> Component.translatable("command.harshwinter.blizzard_stop"), true);
                            return 1;
                        })))
                .then(Commands.literal("season")
                        .executes(ctx -> showSeason(ctx.getSource()))
                        .then(seasonSet))
                .then(Commands.literal("temp")
                        .executes(ctx -> showTemp(ctx.getSource()))
                        .then(Commands.literal("set")
                                .then(Commands.argument("value", FloatArgumentType.floatArg(27, 37))
                                        .executes(ctx -> {
                                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                                            p.setData(ModAttachments.BODY_TEMP, FloatArgumentType.getFloat(ctx, "value"));
                                            return showTemp(ctx.getSource());
                                        })))));
    }

    private static int startBlizzard(CommandSourceStack src, Severity severity, int seconds) {
        BlizzardManager.start(src.getServer().overworld(), severity, seconds * 20);
        src.sendSuccess(() -> Component.translatable("command.harshwinter.blizzard_start",
                Component.translatable(severity.translationKey()), seconds), true);
        return 1;
    }

    private static int setSeason(CommandSourceStack src, Seasons.Season season) {
        ServerLevel overworld = src.getServer().overworld();
        int len = Seasons.daysPerSeason();
        long day = Math.floorDiv(overworld.getDayTime(), 24000L);
        long yearStart = day - Math.floorMod(day, (long) len * 4);
        long target = (yearStart + (long) season.ordinal() * len) * 24000L + 1000L;
        if (target < overworld.getDayTime() - 24000L * len) target += 24000L * len * 4;
        for (ServerLevel l : src.getServer().getAllLevels()) l.setDayTime(target);
        src.sendSuccess(() -> Component.translatable("command.harshwinter.season_set",
                Component.translatable(season.translationKey())), true);
        return 1;
    }

    private static int showSeason(CommandSourceStack src) {
        Seasons.Date d = Seasons.date(src.getServer().overworld());
        src.sendSuccess(() -> Component.translatable("calendar.harshwinter.today",
                Component.translatable(d.season().translationKey()), d.dayInSeason() + 1, d.daysPerSeason()), false);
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
                Math.round(s.insulation() * 100),
                Component.translatable("material.harshwinter." + s.material().key)), false);
        return 1;
    }

    private ModEvents() {}
}
