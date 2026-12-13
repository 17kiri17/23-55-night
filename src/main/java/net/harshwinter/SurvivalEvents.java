package net.harshwinter;

import net.harshwinter.entity.Boar;
import net.harshwinter.entity.Deer;
import net.harshwinter.entity.DogHarness;
import net.harshwinter.fire.FireManager;
import net.harshwinter.item.KnifeItem;
import net.harshwinter.registry.ModAttachments;
import net.harshwinter.registry.ModEffects;
import net.harshwinter.registry.ModEntities;
import net.harshwinter.registry.ModItems;
import net.harshwinter.survival.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.levelgen.Heightmap;

/** События для жажды, болезней, сна, порчи еды, волков, саней и опасностей. */
@EventBusSubscriber(modid = HarshWinter.MODID)
public final class SurvivalEvents {

    // ================================================================ тики

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            if (p.tickCount % 5 == 0) Hazards.tick(p);
            if (p.tickCount % 20 == 0) Avalanche.check(p);
            if (p.tickCount % 40 == 7) net.harshwinter.survival.Icing.tick(p);
            if (p.tickCount % 60 == 13) net.harshwinter.survival.Roofs.tick(p);
            if (p.tickCount % 100 == 21) net.harshwinter.temperature.Wind.tick(p);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD
                && level.getGameTime() % 40 == 0) {
            WinterWolves.tick(level);
        }
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            if (level.getGameTime() % 5 == 0) WorldSeasons.tick(level);
            if (level.getGameTime() % 200 == 0) Livestock.tick(level);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            Health.updateFrostbiteHealth(p);
            Journal.giveOnFirstJoin(p);
        }
    }

    // ================================================================ еда, вода, лекарства

    @SubscribeEvent
    public static void onConsumed(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = event.getItem();
        Thirst.onConsumed(p, stack);
        if (stack.is(ModItems.HERBAL_TEA.get())) Health.cureCold(p);
        if (stack.is(Items.HONEY_BOTTLE)) Health.shortenCold(p, 0.5F);
        if (stack.is(ModItems.VEGETABLE_SOUP.get()) || stack.is(ModItems.MEAT_STEW.get())
                || stack.is(ModItems.FISH_SOUP.get()) || stack.is(ModItems.PORRIDGE.get())) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.WARMTH, 20 * 180, 0));
        }
    }

    /** При сильной жажде здоровье само не восстанавливается. */
    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !p.isCreative()
                && p.getData(ModAttachments.THIRST) < 6.0F && event.getAmount() <= 1.0F
                && !p.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onWakeUp(PlayerWakeUpEvent event) {
        if (!event.wakeImmediately() && event.getEntity() instanceof ServerPlayer p) Health.onSlept(p);
    }

    // ================================================================ блоки

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();

        // Открываешь сундук — досчитываем порчу еды внутри
        if (level instanceof ServerLevel server) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof net.minecraft.world.Container) Spoilage.processContainer(server, pos, be);
        }

        // Вскипятить бутылку воды на горящем костре
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT) && stack.is(Items.POTION)
                && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) {
            if (level instanceof ServerLevel server) {
                stack.shrink(1);
                ItemStack boiled = new ItemStack(ModItems.BOILED_WATER.get());
                if (!player.getInventory().add(boiled)) player.drop(boiled, false);
                server.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 1.0F, 1.0F);
                server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        6, 0.15, 0.1, 0.15, 0.01);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        }
    }

    // ================================================================ волки

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Wolf wolf)) return;
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        // Shift + ПКМ по волку, привязанному к саням, — отвязать
        if (player.isSecondaryUseActive() && wolf.getLeashHolder() instanceof net.harshwinter.entity.Sled) {
            if (!event.getLevel().isClientSide) wolf.dropLeash(true, true);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            return;
        }
        if (!wolf.isTame() || !wolf.isOwnedBy(player) || wolf.isBaby()) return;

        if (stack.is(ModItems.WOLF_COAT.get()) && wolf.getBodyArmorItem().isEmpty()) {
            if (!event.getLevel().isClientSide) {
                wolf.setBodyArmorItem(stack.copyWithCount(1));
                if (!player.hasInfiniteMaterials()) stack.shrink(1);
                wolf.playSound(SoundEvents.ARMOR_EQUIP_WOLF.value(), 1.0F, 1.0F);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        } else if (stack.is(ModItems.DOG_HARNESS.get())) {
            if (!event.getLevel().isClientSide) {
                boolean now = !DogHarness.isHarnessed(wolf);
                DogHarness.setHarnessed(wolf, now);
                if (now && !player.hasInfiniteMaterials()) stack.shrink(1);
                if (!now) {
                    ItemStack back = new ItemStack(ModItems.DOG_HARNESS.get());
                    if (!player.getInventory().add(back)) player.drop(back, false);
                }
                player.displayClientMessage(Component.translatable(now ? "message.harshwinter.harnessed"
                        : "message.harshwinter.unharnessed").withStyle(ChatFormatting.GOLD), true);
                wolf.playSound(SoundEvents.LEASH_KNOT_PLACE, 1.0F, 1.0F);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        }
    }

    // ================================================================ добыча

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        Entity e = event.getEntity();
        if (e.level().isClientSide || !(event.getSource().getEntity() instanceof Player player)) return;
        ItemStack knife = player.getMainHandItem();
        if (!(knife.getItem() instanceof KnifeItem)) return;
        var r = e.level().random;
        EntityType<?> t = e.getType();
        int hides = 0, fat = 0, pelts = 0;
        if (e instanceof net.harshwinter.entity.Bear) {
            pelts = 2 + r.nextInt(2);
            fat = 2 + r.nextInt(2);
        } else if (e instanceof Deer) hides = 1 + r.nextInt(2);
        else if (e instanceof Boar) {
            hides = 1;
            fat = 1 + r.nextInt(2);
        } else if (t == EntityType.PIG || t == EntityType.HOGLIN) fat = 1 + r.nextInt(2);
        else if (t == EntityType.POLAR_BEAR) fat = 2 + r.nextInt(2);
        else if (t == EntityType.COW || t == EntityType.SHEEP) fat = r.nextInt(2);
        if (hides > 0) drop(event, e, new ItemStack(ModItems.RAW_HIDE.get(), hides));
        if (pelts > 0) {
            drop(event, e, new ItemStack(ModItems.RAW_BEAR_PELT.get(), pelts));
            knife.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        }
        if (fat > 0) drop(event, e, new ItemStack(ModItems.ANIMAL_FAT.get(), fat));
        if (hides > 0 && !(e instanceof Deer) && !(e instanceof Boar)) return;
        if (hides > 0) knife.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
    }

    private static void drop(LivingDropsEvent event, Entity e, ItemStack stack) {
        event.getDrops().add(new ItemEntity(e.level(), e.getX(), e.getY(), e.getZ(), stack));
    }

    // ================================================================ скот, рыбалка, лавины

    @SubscribeEvent
    public static void onBreed(net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent event) {
        if (event.getParentA() instanceof net.minecraft.world.entity.animal.Animal a && Livestock.isLivestock(a)
                && !Livestock.canBreed(a.level(), a)) {
            event.setCanceled(true);
            if (event.getCausedByPlayer() != null) {
                event.getCausedByPlayer().displayClientMessage(Component.translatable("message.harshwinter.too_cold_to_breed")
                        .withStyle(ChatFormatting.AQUA), true);
            }
        }
    }

    /** Подлёдная рыбалка: в лунке (вода во льду) часто двойной улов. */
    @SubscribeEvent
    public static void onFished(net.neoforged.neoforge.event.entity.player.ItemFishedEvent event) {
        var hook = event.getHookEntity();
        Level level = hook.level();
        BlockPos pos = hook.blockPosition();
        int ice = 0;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(d)).is(net.minecraft.tags.BlockTags.ICE)) ice++;
        }
        if (ice < 3 || level.random.nextFloat() > 0.5F) return;
        Player p = event.getEntity();
        ItemStack fish = new ItemStack(level.random.nextInt(3) == 0 ? Items.SALMON : Items.COD);
        ItemEntity it = new ItemEntity(level, hook.getX(), hook.getY(), hook.getZ(), fish);
        double dx = p.getX() - hook.getX(), dy = p.getY() - hook.getY(), dz = p.getZ() - hook.getZ();
        it.setDeltaMovement(dx * 0.1, dy * 0.1 + Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz)) * 0.08, dz * 0.1);
        level.addFreshEntity(it);
        p.displayClientMessage(Component.translatable("message.harshwinter.ice_fishing").withStyle(ChatFormatting.AQUA), true);
    }

    @SubscribeEvent
    public static void onExplosion(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            var c = event.getExplosion().center();
            if (c.y >= 90) Avalanche.trigger(level, BlockPos.containing(c), c);
        }
    }

    // ================================================================ шина мода

    @EventBusSubscriber(modid = HarshWinter.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void attributes(EntityAttributeCreationEvent event) {
            event.put(ModEntities.DEER.get(), Deer.createAttributes().build());
            event.put(ModEntities.BOAR.get(), Boar.createAttributes().build());
            event.put(ModEntities.BEAR.get(), net.harshwinter.entity.Bear.createAttributes().build());
        }

        @SubscribeEvent
        public static void spawns(RegisterSpawnPlacementsEvent event) {
            event.register(ModEntities.DEER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Animal::checkAnimalSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
            event.register(ModEntities.BEAR.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Animal::checkAnimalSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
            event.register(ModEntities.BOAR.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Animal::checkAnimalSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }

        private ModBus() {}
    }

    private SurvivalEvents() {}
}
