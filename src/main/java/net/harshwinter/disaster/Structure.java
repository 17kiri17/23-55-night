package net.harshwinter.disaster;

import it.unimi.dsi.fastutil.longs.*;
import net.harshwinter.temperature.Shelter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/**
 * Прочность построек. Запоминаются блоки, поставленные игроками (природные блоки — всегда опора).
 * Если у постройки убрать опору, всё, что висит в воздухе дальше допустимого пролёта, падает.
 * Пролёт зависит от материала: земля и песок — 0 (только столбом), снег/стекло/шерсть — 1,
 * камень и кирпич — 4, дерево и металл — 6.
 */
public final class Structure {
    private static final int MAX_COMPONENT = 1024;

    public static class Data extends SavedData {
        public static final String NAME = "harshwinter_structures";
        final LongOpenHashSet placed = new LongOpenHashSet();

        static Factory<Data> factory() {
            return new Factory<>(Data::new, Data::load, null);
        }

        static Data load(CompoundTag tag, HolderLookup.Provider r) {
            Data d = new Data();
            for (long l : tag.getLongArray("Placed")) d.placed.add(l);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider r) {
            tag.putLongArray("Placed", placed.toLongArray());
            return tag;
        }
    }

    public static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Data.factory(), Data.NAME);
    }

    public static boolean isTracked(ServerLevel level, BlockPos pos) {
        return data(level).placed.contains(pos.asLong());
    }

    /** Блок, который участвует в физике построек. */
    public static boolean isBuildingBlock(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && Shelter.isWall(level, pos, state)
                && !state.hasBlockEntity();
    }

    public static void track(ServerLevel level, BlockPos pos) {
        Data d = data(level);
        if (d.placed.add(pos.asLong())) d.setDirty();
    }

    public static void untrack(ServerLevel level, BlockPos pos) {
        Data d = data(level);
        if (d.placed.remove(pos.asLong())) d.setDirty();
    }

    /** Допустимый пролёт для материала. */
    public static int span(BlockState state) {
        return switch (Shelter.Material.of(state)) {
            case EARTH -> 0;
            case SNOW, GLASS, WOOL, LEAVES -> 1;
            case ICE -> 2;
            case OTHER -> 3;
            case STONE, BRICK -> 4;
            case WOOD, LOG, METAL -> 6;
        };
    }

    private static boolean solidGround(ServerLevel level, BlockPos pos, LongOpenHashSet component) {
        if (component.contains(pos.asLong())) return false;
        BlockState s = level.getBlockState(pos);
        return !s.isAir() && (s.getFluidState().isEmpty() || !s.canBeReplaced());
    }

    /**
     * Проверить постройки вокруг точки (после того как там что-то сломали).
     * @return сколько блоков упало.
     */
    public static int check(ServerLevel level, BlockPos changed) {
        Data d = data(level);
        if (d.placed.isEmpty()) return 0;
        int fell = 0;
        for (Direction dir : Direction.values()) {
            BlockPos n = changed.relative(dir);
            if (d.placed.contains(n.asLong())) fell += checkComponent(level, d, n);
        }
        return fell;
    }

    /** Проверить постройку, в которую входит этот блок (например, только что поставленный). */
    public static int checkAt(ServerLevel level, BlockPos pos) {
        Data d = data(level);
        return d.placed.contains(pos.asLong()) ? checkComponent(level, d, pos) : 0;
    }

    private static int checkComponent(ServerLevel level, Data d, BlockPos seed) {
        // 1) связная группа поставленных игроком блоков
        LongOpenHashSet comp = new LongOpenHashSet();
        LongArrayFIFOQueue q = new LongArrayFIFOQueue();
        comp.add(seed.asLong());
        q.enqueue(seed.asLong());
        while (!q.isEmpty()) {
            long cur = q.dequeueLong();
            BlockPos p = BlockPos.of(cur);
            for (Direction dir : Direction.values()) {
                long n = p.relative(dir).asLong();
                if (!comp.contains(n) && d.placed.contains(n)) {
                    BlockPos np = BlockPos.of(n);
                    BlockState s = level.getBlockState(np);
                    if (!isBuildingBlock(level, np, s)) {
                        d.placed.remove(n); // блок уже не тот (сломан/заменён)
                        continue;
                    }
                    comp.add(n);
                    if (comp.size() > MAX_COMPONENT) return 0; // огромная постройка — не трогаем
                    q.enqueue(n);
                }
            }
        }

        // 2) расстояние до опоры: стоять на земле — 0, вверх по столбу — без штрафа, вбок и вниз — +1
        Long2IntOpenHashMap dist = new Long2IntOpenHashMap();
        dist.defaultReturnValue(Integer.MAX_VALUE);
        // Опора: стоит на земле/природном блоке — 0; прилегает сбоку или сверху к природному блоку — 1
        java.util.ArrayDeque<Long> dq = new java.util.ArrayDeque<>();
        LongArrayList side = new LongArrayList();
        for (long l : comp) {
            BlockPos p = BlockPos.of(l);
            if (solidGround(level, p.below(), comp)) {
                dist.put(l, 0);
                dq.add(l);
            } else {
                for (Direction dir : Direction.values()) {
                    if (dir == Direction.DOWN) continue;
                    if (solidGround(level, p.relative(dir), comp)) {
                        dist.put(l, 1);
                        side.add(l);
                        break;
                    }
                }
            }
        }
        for (long l : side) dq.addLast(l);
        while (!dq.isEmpty()) {
            long cur = dq.pollFirst();
            int dc = dist.get(cur);
            BlockPos p = BlockPos.of(cur);
            for (Direction dir : Direction.values()) {
                long n = p.relative(dir).asLong();
                if (!comp.contains(n)) continue;
                int cost = dir == Direction.UP ? 0 : 1;
                int nd = dc + cost;
                if (nd < dist.get(n)) {
                    dist.put(n, nd);
                    if (cost == 0) dq.addFirst(n);
                    else dq.addLast(n);
                }
            }
        }

        // 3) всё, что дальше своего пролёта, падает (снизу вверх)
        List<BlockPos> falling = new ArrayList<>();
        for (long l : comp) {
            BlockPos p = BlockPos.of(l);
            int dd = dist.get(l);
            if (dd > span(level.getBlockState(p))) falling.add(p);
        }
        falling.sort((a, b) -> Integer.compare(a.getY(), b.getY()));
        for (BlockPos p : falling) {
            d.placed.remove(p.asLong());
            FallingBlockEntity.fall(level, p, level.getBlockState(p));
        }
        if (!falling.isEmpty()) d.setDirty();
        return falling.size();
    }

    private Structure() {}
}
