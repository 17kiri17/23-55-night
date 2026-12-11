package net.harshwinter.survival;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.harshwinter.temperature.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Оттепель и половодье.
 * В первой половине весны реки выходят из берегов (вода разливается по низким берегам),
 * талый снег превращает землю в грязь, по которой тяжело идти.
 * Ко второй половине весны вода уходит, летом грязь подсыхает.
 */
public final class WorldSeasons {
    private static final int RADIUS = 32;
    private static final int MAX_FLOOD = 300;
    private static final int MAX_MUD = 400;

    public static class Data extends SavedData {
        public static final String NAME = "harshwinter_seasons_world";
        final LongArrayList flood = new LongArrayList();
        final LongArrayList mud = new LongArrayList();
        int floodedThisYear;
        int mudThisYear;

        static Factory<Data> factory() {
            return new Factory<>(Data::new, Data::load, null);
        }

        static Data load(CompoundTag tag, HolderLookup.Provider r) {
            Data d = new Data();
            for (long l : tag.getLongArray("Flood")) d.flood.add(l);
            for (long l : tag.getLongArray("Mud")) d.mud.add(l);
            d.floodedThisYear = tag.getInt("FloodedThisYear");
            d.mudThisYear = tag.getInt("MudThisYear");
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider r) {
            tag.putLongArray("Flood", flood.toLongArray());
            tag.putLongArray("Mud", mud.toLongArray());
            tag.putInt("FloodedThisYear", floodedThisYear);
            tag.putInt("MudThisYear", mudThisYear);
            return tag;
        }
    }

    public static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Data.factory(), Data.NAME);
    }

    /** Каждые 5 тиков в Верхнем мире. */
    public static void tick(ServerLevel level) {
        if (!net.harshwinter.Config.SEASONS.get()) return;
        Seasons.Date date = Seasons.date(level);
        Data d = data(level);
        RandomSource r = level.getRandom();
        boolean earlySpring = date.season() == Seasons.Season.SPRING && date.progressInSeason() < 0.5F;

        if (date.season() == Seasons.Season.WINTER && (d.floodedThisYear > 0 || d.mudThisYear > 0)) {
            d.floodedThisYear = 0;
            d.mudThisYear = 0;
            d.setDirty();
        }

        for (ServerPlayer p : level.players()) {
            for (int i = 0; i < 3; i++) {
                int x = p.getBlockX() + r.nextInt(RADIUS * 2 + 1) - RADIUS;
                int z = p.getBlockZ() + r.nextInt(RADIUS * 2 + 1) - RADIUS;
                BlockPos col = new BlockPos(x, 0, z);
                if (!level.hasChunkAt(col)) continue;
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, col);
                if (earlySpring) {
                    flood(level, d, top);
                    if (r.nextInt(3) == 0) makeMud(level, d, top);
                }
            }
        }

        // Вода уходит во второй половине весны и летом, грязь сохнет летом
        boolean recede = date.season() != Seasons.Season.SPRING || date.progressInSeason() >= 0.6F;
        if (recede && !d.flood.isEmpty()) {
            for (int i = 0; i < 20 && !d.flood.isEmpty(); i++) {
                long key = d.flood.removeLong(d.flood.size() - 1);
                BlockPos pos = BlockPos.of(key);
                if (level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.WATER)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            d.setDirty();
        }
        if (date.season() == Seasons.Season.SUMMER && !d.mud.isEmpty() && r.nextInt(4) == 0) {
            long key = d.mud.removeLong(d.mud.size() - 1);
            BlockPos pos = BlockPos.of(key);
            if (level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.MUD)) {
                level.setBlock(pos, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
            }
            d.setDirty();
        }
    }

    private static void flood(ServerLevel level, Data d, BlockPos top) {
        if (d.floodedThisYear >= MAX_FLOOD) return;
        if (!level.getBiome(top).is(BiomeTags.IS_RIVER)) return;
        if (top.getY() > level.getSeaLevel() + 1) return;
        if (!level.getBlockState(top).isAir()) return;
        BlockState ground = level.getBlockState(top.below());
        if (!ground.isSolid()) return;
        boolean nearWater = false;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockState n = level.getBlockState(top.below().relative(dir));
            BlockState n2 = level.getBlockState(top.relative(dir));
            if (n.is(Blocks.WATER) || n2.is(Blocks.WATER)) nearWater = true;
        }
        if (!nearWater) return;
        level.setBlock(top, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        d.flood.add(top.asLong());
        d.floodedThisYear++;
        d.setDirty();
    }

    private static void makeMud(ServerLevel level, Data d, BlockPos top) {
        if (d.mudThisYear >= MAX_MUD) return;
        float biome = level.getBiome(top).value().getBaseTemperature();
        if (biome < 0.2F || biome >= 1.0F) return;
        if (!level.isRaining() && !level.getBlockState(top).is(Blocks.SNOW)) return;
        BlockPos ground = level.getBlockState(top).is(Blocks.SNOW) ? top.below() : top.below();
        BlockState g = level.getBlockState(ground);
        if (!(g.is(Blocks.GRASS_BLOCK) || g.is(Blocks.DIRT))) return;
        if (!level.getBlockState(ground.above()).isAir() && !level.getBlockState(ground.above()).is(Blocks.SNOW)) return;
        level.setBlock(ground, Blocks.MUD.defaultBlockState(), Block.UPDATE_ALL);
        d.mud.add(ground.asLong());
        d.mudThisYear++;
        d.setDirty();
    }

    private WorldSeasons() {}
}
