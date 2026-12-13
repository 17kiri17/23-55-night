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
        // снежные и ледяные кирпичи держатся куполом, как в иглу
        if (state.getBlock() instanceof net.harshwinter.block.SnowBricksBlock) return 3;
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
            FallingBlockEntity fb = FallingBlockEntity.fall(level, p, level.getBlockState(p));
            fb.setHurtsEntities(weight(fb.getBlockState()), 20); // тяжёлое бьёт больнее
        }
        if (!falling.isEmpty()) d.setDirty();
        return falling.size();
    }

    // ---------------------------------------------------------------- вес и раздавливание

    /** Вес блока (условные единицы). */
    public static float weight(BlockState state) {
        return switch (Shelter.Material.of(state)) {
            case LEAVES -> 0.2F;
            case WOOL -> 0.3F;
            case SNOW -> 0.5F;
            case WOOD -> 0.8F;
            case GLASS, ICE -> 1.0F;
            case OTHER, LOG -> 1.5F;
            case EARTH -> 2.0F;
            case STONE, BRICK -> 3.0F;
            case METAL -> 4.0F;
        };
    }

    /** Сколько веса блок выдерживает сверху. */
    public static float strength(BlockState state) {
        return switch (Shelter.Material.of(state)) {
            case LEAVES -> 0.5F;
            case WOOL -> 2.0F;
            case SNOW -> 3.0F;
            case GLASS -> 4.0F;
            case ICE -> 6.0F;
            case EARTH -> 8.0F;
            case OTHER -> 12.0F;
            case WOOD -> 15.0F;
            case LOG -> 30.0F;
            case STONE -> 40.0F;
            case BRICK -> 50.0F;
            case METAL -> 60.0F;
        };
    }

    private static boolean carries(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return isBuildingBlock(level, p, s) && isTracked(level, p);
    }

    /**
     * Проверить столб под только что поставленным блоком: не раздавит ли тяжесть слабый блок внизу.
     * Нагрузка частично расходится вбок по соседним блокам стены (как над окном — перемычка).
     * @return сколько блоков раздавлено
     */
    public static int crush(ServerLevel level, BlockPos placed) {
        if (!carries(level, placed)) return 0;
        BlockPos top = placed;
        for (int i = 0; i < 24 && carries(level, top.above()); i++) top = top.above();
        float load = 0.0F;
        BlockPos p = top;
        for (int i = 0; i < 32; i++) {
            BlockState s = level.getBlockState(p);
            if (load > strength(s)) {
                level.destroyBlock(p, false);
                untrack(level, p);
                level.playSound(null, p, net.minecraft.sounds.SoundEvents.GLASS_BREAK,
                        net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.6F);
                return 1 + check(level, p);
            }
            int side = 0;
            for (Direction d : Direction.Plane.HORIZONTAL) if (carries(level, p.relative(d))) side++;
            load = (load + weight(s)) / (1.0F + side);
            BlockPos below = p.below();
            if (!carries(level, below)) break;
            p = below;
        }
        return 0;
    }

    // ---------------------------------------------------------------- падение деревьев

    /**
     * Срубили бревно: если над ним дерево больше ничем не держится за землю — оно падает целиком.
     * Работает только для природных деревьев (бревенчатые дома игрока не трогаем).
     * @return сколько брёвен упало
     */
    public static int fellTree(ServerLevel level, BlockPos cut) {
        LongOpenHashSet tree = new LongOpenHashSet();
        LongArrayFIFOQueue q = new LongArrayFIFOQueue();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos s = cut.offset(dx, 1, dz);
                if (isWildLog(level, s) && tree.add(s.asLong())) q.enqueue(s.asLong());
            }
        if (tree.isEmpty()) return 0;
        while (!q.isEmpty()) {
            BlockPos p = BlockPos.of(q.dequeueLong());
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos n = p.offset(dx, dy, dz);
                        if (n.equals(cut) || tree.contains(n.asLong()) || !isWildLog(level, n)) continue;
                        tree.add(n.asLong());
                        if (tree.size() > 256) return 0; // огромное — не трогаем
                        q.enqueue(n.asLong());
                    }
        }
        // держится ли хоть одно бревно за землю (не за бревно и не за листву)
        for (long l : tree) {
            BlockPos p = BlockPos.of(l);
            BlockPos b = p.below();
            if (b.equals(cut) || tree.contains(b.asLong())) continue;
            BlockState s = level.getBlockState(b);
            if (!s.isAir() && !s.is(net.minecraft.tags.BlockTags.LEAVES) && !s.canBeReplaced()) return 0;
        }
        List<BlockPos> logs = new ArrayList<>();
        for (long l : tree) logs.add(BlockPos.of(l));
        logs.sort((a, b) -> Integer.compare(a.getY(), b.getY()));
        for (BlockPos p : logs) {
            FallingBlockEntity fb = FallingBlockEntity.fall(level, p, level.getBlockState(p));
            fb.setHurtsEntities(2.0F, 20);
        }
        level.playSound(null, cut, net.minecraft.sounds.SoundEvents.WOOD_BREAK,
                net.minecraft.sounds.SoundSource.BLOCKS, 1.5F, 0.5F);
        return logs.size();
    }

    private static boolean isWildLog(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).is(net.minecraft.tags.BlockTags.LOGS) && !isTracked(level, p);
    }

    private Structure() {}
}
