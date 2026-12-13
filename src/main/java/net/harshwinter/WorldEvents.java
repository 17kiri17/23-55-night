package net.harshwinter;

import net.harshwinter.disaster.Structure;
import net.harshwinter.registry.ModItems;
import net.harshwinter.survival.Clothing;
import net.harshwinter.survival.Thirst;
import net.harshwinter.survival.Icing;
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

/** События для прочности построек, одежды, питья из воды и оружия. */
@EventBusSubscriber(modid = HarshWinter.MODID)
public final class WorldEvents {

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            // все рецепты мода сразу видны в книге рецептов
            var ours = p.server.getRecipeManager().getRecipes().stream()
                    .filter(r -> r.id().getNamespace().equals(HarshWinter.MODID)).toList();
            p.awardRecipes(ours);
        }
    }

    // ---------------------------------------------------------------- постройки

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Player)) return;
        BlockPos pos = event.getPos();
        if (net.harshwinter.survival.Icing.isOpenable(event.getPlacedBlock())) net.harshwinter.survival.Icing.markUsed(level, pos);
        if (!Config.STRUCTURAL_COLLAPSE.get()) return;
        if (Structure.isBuildingBlock(level, pos, event.getPlacedBlock())) {
            BlockPos at = pos.immutable();
            Structure.track(level, at);
            // поставленный «в воздух» блок без опоры сразу падает
            level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> {
                if (Structure.checkAt(level, at) == 0 && Config.CRUSHING.get()) Structure.crush(level, at);
            }));
        }
    }

    /** Упавший блок приземлился — он снова часть постройки и тоже может упасть, если убрать опору. */
    @SubscribeEvent
    public static void onEntityLeave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.item.FallingBlockEntity fb)
                || !(event.getLevel() instanceof ServerLevel level) || !Config.STRUCTURAL_COLLAPSE.get()) return;
        BlockPos pos = fb.blockPosition();
        if (!level.isLoaded(pos)) return;
        BlockState s = level.getBlockState(pos);
        if (s.is(fb.getBlockState().getBlock()) && Structure.isBuildingBlock(level, pos, s)) Structure.track(level, pos.immutable());
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Config.STRUCTURAL_COLLAPSE.get()) return;
        BlockPos pos = event.getPos().immutable();
        boolean wildLog = event.getState().is(net.minecraft.tags.BlockTags.LOGS) && !Structure.isTracked(level, pos);
        if (wildLog && Config.TREE_FELLING.get()) {
            level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> Structure.fellTree(level, pos)));
        }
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
        if (frozenUse(event)) return;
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

    // ---------------------------------------------------------------- промёрзшая земля

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        BlockPos pos = event.getPosition().orElse(null);
        if (pos == null) return;
        if (net.harshwinter.survival.FrozenGround.isFrozen(event.getEntity(), pos, event.getState())) {
            event.setNewSpeed(event.getNewSpeed()
                    * net.harshwinter.survival.FrozenGround.slowdown(event.getEntity().getMainHandItem()));
        }
    }

    @SubscribeEvent
    public static void onTill(BlockEvent.BlockToolModificationEvent event) {
        if (event.getItemAbility() != net.neoforged.neoforge.common.ItemAbilities.HOE_TILL) return;
        Player p = event.getPlayer();
        if (p == null) return;
        if (net.harshwinter.survival.FrozenGround.isFrozen(p, event.getPos(), event.getState())) {
            event.setCanceled(true);
            if (!event.isSimulated() && !p.level().isClientSide) {
                p.displayClientMessage(Component.translatable("message.harshwinter.ground_frozen")
                        .withStyle(net.minecraft.ChatFormatting.AQUA), true);
            }
        }
    }

    // ---------------------------------------------------------------- обледенение

    /** Растопить лёд факелом/огнивом; примёрзшую дверь не открыть. @return событие отменено */
    private static boolean frozenUse(PlayerInteractEvent.RightClickBlock event) {
        if (!Config.ICING.get()) return false;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        Player p = event.getEntity();
        ItemStack stack = event.getItemStack();
        BlockState state = level.getBlockState(pos);

        if (Icing.isHeatTool(stack) && Icing.hasIceNear(level, pos)) {
            if (!level.isClientSide) {
                Icing.thawAround(level, pos, 2);
                if (stack.isDamageableItem()) stack.hurtAndBreak(1, p, net.minecraft.world.entity.LivingEntity.getSlotForHand(event.getHand()));
                p.displayClientMessage(Component.translatable("message.harshwinter.thawed")
                        .withStyle(net.minecraft.ChatFormatting.GOLD), true);
            }
            cancel(event);
            return true;
        }
        if (!Icing.isOpenable(state) || event.getHand() != InteractionHand.MAIN_HAND) return false;
        if (p.isSecondaryUseActive() && !stack.isEmpty()) return false; // ставит блок, а не открывает
        boolean frozen = Icing.isFrozen(level, pos);
        if (!frozen && level instanceof ServerLevel sl) {
            frozen = Icing.tryFreezeOnUse(sl, pos);
            if (!frozen) Icing.markUsed(sl, pos);
        }
        if (!frozen) return false;
        if (p instanceof ServerPlayer sp) {
            p.displayClientMessage(Component.translatable("message.harshwinter.door_frozen")
                    .withStyle(net.minecraft.ChatFormatting.AQUA), true);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.GLASS_HIT, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.7F);
            for (BlockPos q : new BlockPos[]{pos, pos.above(), pos.below()}) {
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(level, q));
            }
        }
        cancel(event);
        return true;
    }

    private static void cancel(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    private WorldEvents() {}
}
