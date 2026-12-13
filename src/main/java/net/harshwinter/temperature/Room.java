package net.harshwinter.temperature;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Анализ помещения: «заливает» воздух от точки, пока не упрётся в стены.
 * Если заливка не вытекла наружу — это замкнутая комната. Считаем:
 * объём, теплоизоляцию стен, мощность источников тепла, долю стеклянной крыши
 * и огонь без дымохода. Открытая дверь — дыра, через которую тепло уходит.
 */
public final class Room {
    public static final int MAX_VOLUME = 1500;
    private static final int MAX_HORIZONTAL = 24;
    private static final int MAX_DOWN = 8;
    private static final int MAX_UP = 12;

    /** Коэффициент: сколько °C даёт 1 единица мощности на 1 блок объёма (до учёта изоляции). */
    public static final float HEAT_FACTOR = 20.0F;
    public static final float MAX_ROOM_HEAT = 40.0F;

    public record Result(boolean enclosed, int volume, float insulation, Shelter.Material material,
                         float power, float glassRoof, int smoke, boolean openDoor, long anchor, float warmUp,
                         int drafts, boolean warmFloor) {
        public static final Result OPEN = new Result(false, 0, 0.0F, Shelter.Material.OTHER, 0.0F, 0.0F, 0, false, 0L, 1.0F, 0, false);
        public static final Result OPEN_DOOR = new Result(false, 0, 0.0F, Shelter.Material.OTHER, 0.0F, 0.0F, 0, true, 0L, 1.0F, 0, false);

        /** Сквозняки: каждая щель уносит 3 % тепла (не больше половины). */
        public float draftLoss() {
            return Math.max(0.5F, 1.0F - 0.03F * drafts);
        }

        /** Остывание: чем теплее стены и чем они массивнее, тем дольше держится тепло (сек). */
        public float coolDown() {
            return warmUp * (1.0F + 3.0F * insulation);
        }

        /** Сколько °C добавляет отопление в этой комнате. */
        public float heating() {
            if (!enclosed || volume <= 0) return 0.0F;
            float retention = 0.5F + 0.5F * insulation;
            return Mth.clamp(power / volume * HEAT_FACTOR * retention * draftLoss(), -30.0F, MAX_ROOM_HEAT);
        }

        /** Сколько нужно мощности, чтобы отопление дало +targetHeat °C. */
        public float powerNeededFor(float targetHeat) {
            float retention = 0.5F + 0.5F * insulation;
            return targetHeat * volume / (HEAT_FACTOR * retention * draftLoss());
        }

        public boolean isGreenhouse() {
            return enclosed && glassRoof >= 0.5F;
        }
    }

    public static Result analyze(Level level, BlockPos start) {
        if (Shelter.isWall(level, start, level.getBlockState(start))) start = start.above();
        if (Shelter.isWall(level, start, level.getBlockState(start))) return Result.OPEN;

        LongOpenHashSet visited = new LongOpenHashSet();
        LongOpenHashSet walls = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        visited.add(start.asLong());
        queue.enqueue(start.asLong());

        float power = 0.0F;
        float insulationSum = 0.0F, warmSum = 0.0F;
        long anchor = start.asLong();
        int[] materialCounts = new int[Shelter.Material.values().length];
        int roofCells = 0, glassRoofCells = 0, smoke = 0;
        boolean openDoor = false;
        int drafts = 0;
        boolean warmFloor = false;
        LongOpenHashSet floorHeaters = new LongOpenHashSet();

        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty()) {
            long cur = queue.dequeueLong();
            int cx = BlockPos.getX(cur), cy = BlockPos.getY(cur), cz = BlockPos.getZ(cur);

            // Источник тепла прямо в воздухе комнаты (костёр, факел, фонарь, огонь)
            BlockState here = level.getBlockState(p.set(cx, cy, cz));
            if (!here.isAir()) {
                if (Shelter.isOpenDoor(here)) openDoor = true;
                HeatSources.Source s = HeatSources.sourceOf(here);
                if (s != null) {
                    power += s.power();
                    if (Chimney.needsChimney(here) && !Chimney.isVented(level, p.immutable(), here)) smoke++;
                }
            }

            for (Direction d : Direction.values()) {
                int nx = cx + d.getStepX(), ny = cy + d.getStepY(), nz = cz + d.getStepZ();
                if (Math.abs(nx - start.getX()) > MAX_HORIZONTAL || Math.abs(nz - start.getZ()) > MAX_HORIZONTAL
                        || ny < start.getY() - MAX_DOWN || ny > start.getY() + MAX_UP) {
                    return openDoor ? Result.OPEN_DOOR : Result.OPEN;
                }
                long key = BlockPos.asLong(nx, ny, nz);
                if (visited.contains(key) || walls.contains(key)) continue;
                p.set(nx, ny, nz);
                if (!level.isLoaded(p)) return Result.OPEN;
                BlockState state = level.getBlockState(p);
                if (Shelter.isWall(level, p, state)) {
                    walls.add(key);
                    Shelter.Material m = Shelter.Material.of(state);
                    // утеплитель (войлок) на этой стене изнутри: тепло держится лучше, щелей нет
                    boolean lined = here.getBlock() instanceof net.harshwinter.block.FeltLiningBlock
                            && net.minecraft.world.level.block.MultifaceBlock.hasFace(here, d);
                    boolean draft = !lined && isDraft(level, p, state);
                    if (draft) drafts++;
                    // двойная стена (за блоком ещё один) держит тепло заметно лучше
                    BlockPos behind = new BlockPos(nx + d.getStepX(), ny + d.getStepY(), nz + d.getStepZ());
                    BlockState back = level.getBlockState(behind);
                    boolean thick = !back.isAir() && Shelter.isWall(level, behind, back);
                    float ins = thick ? Math.min(1.0F, m.insulation * 1.25F + 0.05F) : m.insulation;
                    if (lined) ins = Math.min(1.0F, ins + 0.3F);
                    if (draft) ins *= 0.6F;
                    if (!thick) ins *= Wind.wallFactor(level, d); // наветренную стену продувает
                    insulationSum += ins;
                    warmSum += m.warmUp * (thick ? 1.5F : 1.0F);
                    materialCounts[m.ordinal()]++;
                    HeatSources.Source s = HeatSources.sourceOf(state);
                    if (s != null) {
                        power += s.power(); // печь, встроенная в стену
                        if (Chimney.needsChimney(state) && !Chimney.isVented(level, p.immutable(), state)) smoke++;
                    }
                    // тёплый пол: печь или костёр прямо под полом греет комнату снизу
                    if (d == Direction.DOWN) {
                        for (int k = 1; k <= 2; k++) {
                            BlockPos under = new BlockPos(nx, ny - k, nz);
                            HeatSources.Source hs = HeatSources.sourceOf(level.getBlockState(under));
                            if (hs != null && hs.power() > 0 && floorHeaters.add(under.asLong())) {
                                power += hs.power() * FLOOR_SHARE;
                                warmFloor = true;
                            }
                        }
                    }
                    if (d == Direction.UP) {
                        roofCells++;
                        if (m == Shelter.Material.GLASS) glassRoofCells++;
                    }
                } else {
                    visited.add(key);
                    if (key < anchor) anchor = key;
                    if (visited.size() > MAX_VOLUME) return openDoor ? Result.OPEN_DOOR : Result.OPEN;
                    queue.enqueue(key);
                }
            }
        }

        if (walls.isEmpty()) return Result.OPEN;
        Shelter.Material main = Shelter.Material.OTHER;
        int best = -1;
        for (Shelter.Material m : Shelter.Material.values()) {
            if (materialCounts[m.ordinal()] > best) {
                best = materialCounts[m.ordinal()];
                main = m;
            }
        }
        float insulation = Mth.clamp(insulationSum / walls.size(), 0.0F, 1.0F);
        float glass = roofCells == 0 ? 0.0F : (float) glassRoofCells / roofCells;
        float warmUp = Math.max(1.0F, warmSum / walls.size());
        return new Result(true, visited.size(), insulation, main, power, glass, smoke, false, anchor, warmUp, drafts, warmFloor);
    }

    /** Доля мощности печи под полом, которая уходит в комнату сверху. */
    public static final float FLOOR_SHARE = 0.6F;

    /** Щель в стене: ступени, плиты, стеклянные панели, заборы — не сплошной блок (двери и люки не считаются). */
    public static boolean isDraft(Level level, BlockPos pos, BlockState state) {
        if (state.isCollisionShapeFullBlock(level, pos)) return false;
        if (state.is(net.minecraft.tags.BlockTags.DOORS) || state.is(net.minecraft.tags.BlockTags.TRAPDOORS)) return false;
        if (state.getBlock() instanceof net.harshwinter.block.ChimneyBlock) return false;
        return !state.is(net.minecraft.tags.BlockTags.LEAVES);
    }

    private Room() {}
}
