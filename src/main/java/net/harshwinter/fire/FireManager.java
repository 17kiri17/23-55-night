package net.harshwinter.fire;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.harshwinter.Config;
import net.harshwinter.block.HeaterBlock;
import net.harshwinter.block.HeaterBlockEntity;
import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.blizzard.Severity;
import net.harshwinter.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Костры горят, пока есть топливо, и гаснут в бурю на ветру. Факелы прогорают.
 * Разжечь можно огнивом, огненным зарядом, лучковым сверлом с трутом или (с шансом) горящим факелом.
 */
public final class FireManager {
    /** Топливо костра при разжигании «на щепках», если дров не подкинули. */
    public static final int KINDLING = 1200;
    public static final int MAX_CAMPFIRE_FUEL = 20 * 60 * 15;
    /** Во сколько раз дольше горит топливо в костре по сравнению с печью. */
    public static final int CAMPFIRE_FUEL_FACTOR = 4;

    private FireManager() {}

    public static FireData data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FireData.factory(), FireData.NAME);
    }

    // ---------------------------------------------------------------- костры

    public static boolean isCampfire(BlockState state) {
        return state.getBlock() instanceof CampfireBlock;
    }

    public static int campfireFuel(ServerLevel level, BlockPos pos) {
        return data(level).campfires.getOrDefault(pos.asLong(), 0);
    }

    /** @return false, если костёр уже полон. */
    public static boolean addCampfireFuel(ServerLevel level, BlockPos pos, int ticks) {
        FireData d = data(level);
        int cur = d.campfires.getOrDefault(pos.asLong(), 0);
        if (cur >= MAX_CAMPFIRE_FUEL - 200) return false;
        d.campfires.put(pos.asLong(), Math.min(MAX_CAMPFIRE_FUEL, cur + ticks));
        d.setDirty();
        return true;
    }

    /** Новый костёр, поставленный игроком: потухший и без топлива. */
    public static void trackNewCampfire(ServerLevel level, BlockPos pos) {
        FireData d = data(level);
        d.campfires.put(pos.asLong(), 0);
        d.setDirty();
    }

    public static Component campfireInfo(int fuel, boolean lit) {
        if (fuel <= 0) {
            return Component.translatable(lit ? "message.harshwinter.campfire_dying" : "message.harshwinter.campfire_empty")
                    .withStyle(ChatFormatting.GRAY);
        }
        int sec = fuel / 20;
        return Component.translatable("message.harshwinter.campfire_fuel", String.format("%d:%02d", sec / 60, sec % 60))
                .withStyle(ChatFormatting.GOLD);
    }

    // ---------------------------------------------------------------- факелы

    public static void trackTorch(ServerLevel level, BlockPos pos) {
        if (!Config.TORCHES_BURN_OUT.get()) return;
        FireData d = data(level);
        int t = Config.TORCH_BURN_TIME.get();
        d.torches.put(pos.asLong(), t / 2 + level.getRandom().nextInt(t / 2 + 1));
        d.setDirty();
    }

    // ---------------------------------------------------------------- разжигание

    /** Можно ли поджечь этот блок. */
    public static boolean canIgnite(BlockState state) {
        if (isCampfire(state)) {
            return !state.getValue(CampfireBlock.LIT) && !state.getValue(BlockStateProperties.WATERLOGGED);
        }
        if (state.getBlock() instanceof HeaterBlock) return !state.getValue(HeaterBlock.LIT);
        if (state.getBlock() instanceof net.harshwinter.block.OilLampBlock) return !state.getValue(net.harshwinter.block.OilLampBlock.LIT);
        return state.is(ModBlocks.BURNT_TORCH.get()) || state.is(ModBlocks.BURNT_WALL_TORCH.get());
    }

    /** Разжечь блок. @return true, если загорелось. */
    public static boolean ignite(Level level, BlockPos pos, BlockState state, Player player) {
        if (!canIgnite(state)) return false;
        if (level.isClientSide) return true;
        ServerLevel server = (ServerLevel) level;

        if (isCampfire(state)) {
            level.setBlock(pos, state.setValue(CampfireBlock.LIT, true), Block.UPDATE_ALL);
            FireData d = data(server);
            if (d.campfires.getOrDefault(pos.asLong(), 0) < KINDLING) {
                d.campfires.put(pos.asLong(), KINDLING);
                d.setDirty();
            }
        } else if (state.getBlock() instanceof HeaterBlock) {
            if (level.getBlockEntity(pos) instanceof HeaterBlockEntity heater) {
                if (!heater.ignite()) {
                    if (player != null) {
                        player.displayClientMessage(Component.translatable("message.harshwinter.heater_no_fuel")
                                .withStyle(ChatFormatting.YELLOW), true);
                    }
                    return false;
                }
            }
        } else if (state.getBlock() instanceof net.harshwinter.block.OilLampBlock) {
            if (!(level.getBlockEntity(pos) instanceof net.harshwinter.block.OilLampBlockEntity lamp) || !lamp.ignite()) {
                if (player != null) {
                    player.displayClientMessage(Component.translatable("message.harshwinter.lamp_no_fuel")
                            .withStyle(ChatFormatting.YELLOW), true);
                }
                return false;
            }
        } else if (state.is(ModBlocks.BURNT_TORCH.get())) {
            level.setBlock(pos, Blocks.TORCH.defaultBlockState(), Block.UPDATE_ALL);
            trackTorch(server, pos);
        } else if (state.is(ModBlocks.BURNT_WALL_TORCH.get())) {
            level.setBlock(pos, Blocks.WALL_TORCH.defaultBlockState()
                    .setValue(WallTorchBlock.FACING, state.getValue(WallTorchBlock.FACING)), Block.UPDATE_ALL);
            trackTorch(server, pos);
        }
        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 1.2F);
        return true;
    }

    /**
     * Шанс разжечь огонь вручную (сверло, факел) в этой точке.
     * На ветру и под дождём разжечь труднее, в ледяной шторм на улице почти невозможно.
     */
    public static float ignitionChance(Level level, BlockPos pos, float base) {
        boolean exposed = level.canSeeSky(pos.above());
        if (!exposed) return base;
        float c = base;
        if (level.isRainingAt(pos.above())) c *= 0.4F;
        float b = BlizzardManager.intensity(level);
        if (b > 0.0F) {
            Severity s = BlizzardManager.severity(level);
            c *= switch (s) {
                case WEAK -> 0.7F;
                case STRONG -> 0.35F;
                case EXTREME -> 0.1F;
            };
        }
        return c;
    }

    // ---------------------------------------------------------------- тик

    /** Раз в секунду для каждого измерения. */
    public static void tick(ServerLevel level) {
        FireData d = data(level);
        if (d.campfires.isEmpty() && d.torches.isEmpty()) return;
        RandomSource r = level.getRandom();
        float blizzard = BlizzardManager.intensity(level);
        Severity severity = BlizzardManager.severity(level);
        boolean changed = false;

        // --- костры
        if (Config.CAMPFIRE_FUEL.get()) {
            ObjectIterator<Long2IntMap.Entry> it = d.campfires.long2IntEntrySet().iterator();
            while (it.hasNext()) {
                Long2IntMap.Entry e = it.next();
                BlockPos pos = BlockPos.of(e.getLongKey());
                if (!level.isLoaded(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (!isCampfire(state)) {
                    it.remove();
                    changed = true;
                    continue;
                }
                if (!state.getValue(CampfireBlock.LIT)) continue;

                boolean exposed = level.canSeeSky(pos.above());
                int burn = 20;
                float outChance = 0.0F;
                if (exposed) {
                    if (level.isRainingAt(pos.above())) {
                        burn *= 2;
                        if (e.getIntValue() < 600) outChance = 0.02F;
                    }
                    if (blizzard > 0.3F) {
                        switch (severity) {
                            case WEAK -> burn *= 2;
                            case STRONG -> {
                                burn *= 3;
                                if (e.getIntValue() < 2400) outChance = 0.03F;
                            }
                            case EXTREME -> {
                                burn *= 4;
                                if (e.getIntValue() < 6000) outChance = 0.08F;
                            }
                        }
                    }
                }
                int fuel = e.getIntValue() - burn;
                e.setValue(Math.max(0, fuel));
                changed = true;
                if (fuel <= 0 || r.nextFloat() < outChance) {
                    extinguishCampfire(level, pos, state);
                }
            }
        }

        // --- факелы
        if (Config.TORCHES_BURN_OUT.get()) {
            ObjectIterator<Long2IntMap.Entry> it = d.torches.long2IntEntrySet().iterator();
            while (it.hasNext()) {
                Long2IntMap.Entry e = it.next();
                BlockPos pos = BlockPos.of(e.getLongKey());
                if (!level.isLoaded(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (!state.is(Blocks.TORCH) && !state.is(Blocks.WALL_TORCH)) {
                    it.remove();
                    changed = true;
                    continue;
                }
                boolean exposed = level.canSeeSky(pos);
                int burn = 20;
                float outChance = 0.0F;
                if (exposed) {
                    if (level.isRainingAt(pos)) {
                        burn *= 3;
                        outChance = 0.002F;
                    }
                    if (blizzard > 0.3F) {
                        switch (severity) {
                            case WEAK -> burn *= 2;
                            case STRONG -> {
                                burn *= 4;
                                outChance = 0.01F;
                            }
                            case EXTREME -> {
                                burn *= 8;
                                outChance = 0.05F;
                            }
                        }
                    }
                }
                int left = e.getIntValue() - burn;
                changed = true;
                if (left <= 0 || r.nextFloat() < outChance) {
                    burnOutTorch(level, pos, state);
                    it.remove();
                } else {
                    e.setValue(left);
                }
            }
        }
        if (changed) d.setDirty();
    }

    public static void extinguishCampfire(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.0F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                8, 0.2, 0.2, 0.2, 0.02);
    }

    private static void burnOutTorch(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState burnt = state.is(Blocks.WALL_TORCH)
                ? ModBlocks.BURNT_WALL_TORCH.get().defaultBlockState()
                        .setValue(WallTorchBlock.FACING, state.getValue(WallTorchBlock.FACING))
                : ModBlocks.BURNT_TORCH.get().defaultBlockState();
        level.setBlock(pos, burnt, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.6F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
                4, 0.05, 0.05, 0.05, 0.01);
    }

    /** Используется, чтобы отличить «настоящий» факел от прогоревшего в обработчиках. */
    public static boolean isLitTorchBlock(BlockState state) {
        return state.getBlock() instanceof TorchBlock && (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH));
    }
}
