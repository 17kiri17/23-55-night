package net.harshwinter.survival;

import net.harshwinter.Config;
import net.harshwinter.block.RimeBlock;
import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.disaster.Structure;
import net.harshwinter.registry.ModBlocks;
import net.harshwinter.temperature.HeatSources;
import net.harshwinter.temperature.Room;
import net.harshwinter.temperature.RoomThermal;
import net.harshwinter.temperature.Shelter;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Обледенение. В мороз на постройках нарастает наледь, окна покрываются инеем,
 * а двери, люки и калитки, которые долго не открывали, примерзают.
 * Всё это тает в тепле (печь, костёр, оттепель) или если растопить факелом/огнивом.
 * Наледь можно и просто сбить (ледорубом быстрее).
 */
public final class Icing {
    /** Ниже этой температуры на стенах нарастает наледь. */
    public static final float RIME_TEMP = -8.0F;
    /** Ниже этой температуры окна покрываются инеем. */
    public static final float GLASS_TEMP = -10.0F;
    /** Ниже этой температуры дверь, которую долго не открывали, примерзает. */
    public static final float DOOR_TEMP = -12.0F;
    /** Сколько тиков дверь должна простоять закрытой, чтобы примёрзнуть (5 минут). */
    public static final long DOOR_IDLE = 6000L;

    private static final Map<UUID, Float> ROOM_TEMP = new HashMap<>();
    private static final Map<Level, Map<Long, Long>> DOOR_USED = new java.util.WeakHashMap<>();

    /** Температура комнаты, где стоит игрок (NaN — не в комнате). Обновляется раз в секунду. */
    public static void rememberRoom(ServerPlayer player, float temperature) {
        ROOM_TEMP.put(player.getUUID(), temperature);
    }

    // ---------------------------------------------------------------- что может обледенеть

    public static boolean isOpenable(BlockState s) {
        return s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS) || s.is(BlockTags.FENCE_GATES);
    }

    public static boolean isPlainGlass(BlockState s) {
        return s.is(Blocks.GLASS) || s.is(Blocks.GLASS_PANE);
    }

    public static boolean isFrosted(BlockState s) {
        return s.is(ModBlocks.FROSTED_GLASS.get()) || s.is(ModBlocks.FROSTED_GLASS_PANE.get());
    }

    /** Постройки обледеневают, природные скалы и земля — нет (иначе весь мир покроется коркой). */
    public static boolean freezable(ServerLevel level, BlockPos pos, BlockState s) {
        if (s.isAir() || s.getBlock() instanceof RimeBlock) return false;
        if (isOpenable(s) || isPlainGlass(s) || isFrosted(s)) return true;
        if (s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS)) return true;
        Shelter.Material m = Shelter.Material.of(s);
        if (m == Shelter.Material.BRICK || m == Shelter.Material.WOOD || m == Shelter.Material.LOG
                || m == Shelter.Material.METAL || m == Shelter.Material.WOOL) return true;
        return Structure.isTracked(level, pos);
    }

    // ---------------------------------------------------------------- температура

    /** Температура воздуха в точке для обледенения: улица, комната (с печью) или подвал. */
    public static float airTemperature(ServerLevel level, BlockPos pos, ServerPlayer near) {
        float t;
        if (level.canSeeSky(pos)) {
            t = TemperatureLogic.ambient(level, pos, 0.0F);
        } else {
            Float room = near == null ? null : ROOM_TEMP.get(near.getUUID());
            if (room != null && !room.isNaN() && pos.closerThan(near.blockPosition(), 8.0)) {
                t = room;
            } else {
                Room.Result r = Room.analyze(level, pos);
                t = r.enclosed()
                        ? TemperatureLogic.ambient(level, pos, r.insulation()) + RoomThermal.current(level, r)
                        : TemperatureLogic.ambient(level, pos, 0.5F);
            }
        }
        return t + HeatSources.heatAround(level, Vec3.atCenterOf(pos));
    }

    /** Окно мёрзнет от уличного холода, если рядом нет печи или огня. */
    public static float glassTemperature(ServerLevel level, BlockPos pos) {
        return TemperatureLogic.ambient(level, pos, 0.0F) + HeatSources.heatAround(level, Vec3.atCenterOf(pos));
    }

    private static float chance(float t, float threshold, float blizzard) {
        float c = Math.min(1.0F, (threshold - t) / 12.0F) * 0.5F;
        return c * (1.0F + 1.5F * blizzard);
    }

    // ---------------------------------------------------------------- рост и таяние

    /** Раз в 2 секунды вокруг игрока: случайные точки покрываются наледью или инеем. */
    public static void tick(ServerPlayer player) {
        if (!Config.ICING.get()) return;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) return;
        RandomSource r = level.random;
        float blizzard = BlizzardManager.intensity(level);
        BlockPos center = player.blockPosition();
        for (int i = 0; i < 16; i++) {
            BlockPos q = center.offset(r.nextInt(25) - 12, r.nextInt(11) - 4, r.nextInt(25) - 12);
            if (!level.isLoaded(q)) continue;
            BlockState s = level.getBlockState(q);
            if (isPlainGlass(s)) {
                if (TemperatureLogic.ambient(level, q, 0.0F) >= GLASS_TEMP) continue;
                float t = glassTemperature(level, q);
                if (t < GLASS_TEMP && r.nextFloat() < chance(t, GLASS_TEMP, blizzard)) frostGlass(level, q);
            } else if (s.getBlock() instanceof net.harshwinter.block.IcicleBlock) {
                tickIcicle(level, q, s, r);
            } else if (s.isAir() && isEave(level, q)) {
                float t = TemperatureLogic.ambient(level, q, 0.0F);
                // сосульки растут, когда днём подтаивает, а в тени снова замерзает
                if (t < 0.0F && t > -25.0F && r.nextFloat() < (level.isDay() ? 0.35F : 0.12F)) {
                    level.setBlock(q, ModBlocks.ICICLE.get().defaultBlockState(), Block.UPDATE_ALL);
                }
            } else if (s.isAir() || s.getBlock() instanceof RimeBlock) {
                List<Direction> faces = freeFaces(level, q, s);
                if (faces.isEmpty()) continue;
                if (TemperatureLogic.ambient(level, q, 0.0F) >= RIME_TEMP) continue; // даже на улице тепло
                float t = airTemperature(level, q, player);
                if (t < RIME_TEMP && r.nextFloat() < chance(t, RIME_TEMP, blizzard)) {
                    addRime(level, q, faces.get(r.nextInt(faces.size())));
                }
            }
        }
    }

    private static List<Direction> freeFaces(ServerLevel level, BlockPos q, BlockState here) {
        List<Direction> out = new ArrayList<>(2);
        for (Direction d : Direction.values()) {
            if (here.getBlock() instanceof RimeBlock && MultifaceBlock.hasFace(here, d)) continue;
            BlockPos n = q.relative(d);
            BlockState ns = level.getBlockState(n);
            if (freezable(level, n, ns) && RimeBlock.canHold(level, n, d)) out.add(d);
        }
        return out;
    }

    /** Добавить наледь в воздушный блок pos на грань в сторону dir. */
    public static boolean addRime(ServerLevel level, BlockPos pos, Direction dir) {
        BlockState here = level.getBlockState(pos);
        if (!here.isAir() && !(here.getBlock() instanceof RimeBlock)) return false;
        if (!RimeBlock.canHold(level, pos.relative(dir), dir)) return false;
        BlockState base = here.getBlock() instanceof RimeBlock ? here : ModBlocks.RIME.get().defaultBlockState();
        level.setBlock(pos, base.setValue(MultifaceBlock.getFaceProperty(dir), true), Block.UPDATE_ALL);
        return true;
    }

    public static void frostGlass(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.is(Blocks.GLASS)) level.setBlock(pos, ModBlocks.FROSTED_GLASS.get().defaultBlockState(), Block.UPDATE_ALL);
        else if (s.is(Blocks.GLASS_PANE)) level.setBlock(pos, ModBlocks.FROSTED_GLASS_PANE.get().withPropertiesOf(s), Block.UPDATE_ALL);
    }

    public static void thawGlass(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.is(ModBlocks.FROSTED_GLASS.get())) level.setBlock(pos, Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
        else if (s.is(ModBlocks.FROSTED_GLASS_PANE.get())) level.setBlock(pos, Blocks.GLASS_PANE.withPropertiesOf(s), Block.UPDATE_ALL);
    }

    /** Случайный тик наледи: в тепле тает, в лютый мороз нарастает на соседние грани. */
    public static void tickRime(ServerLevel level, BlockPos pos, BlockState state, RandomSource r) {
        float t = airTemperature(level, pos, null);
        if (t > 0.5F || !Config.ICING.get()) {
            level.removeBlock(pos, false);
            level.sendParticles(ParticleTypes.DRIPPING_WATER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    4, 0.3, 0.3, 0.3, 0.0);
        } else if (t < RIME_TEMP - 6.0F && r.nextInt(4) == 0) {
            List<Direction> faces = freeFaces(level, pos, state);
            if (!faces.isEmpty()) addRime(level, pos, faces.get(r.nextInt(faces.size())));
        }
    }

    public static void tickFrostedGlass(ServerLevel level, BlockPos pos, BlockState state) {
        if (glassTemperature(level, pos) > GLASS_TEMP + 6.0F || !Config.ICING.get()) thawGlass(level, pos);
    }

    // ---------------------------------------------------------------- сосульки

    /** Край крыши: сверху блок постройки, снизу пусто, а сбоку — открытое небо. */
    public static boolean isEave(ServerLevel level, BlockPos q) {
        BlockPos up = q.above();
        BlockState roof = level.getBlockState(up);
        if (!roof.isFaceSturdy(level, up, Direction.DOWN) || !freezable(level, up, roof)) return false;
        if (!level.getBlockState(q.below()).isAir()) return false;
        if (level.canSeeSky(q)) return false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.canSeeSky(q.relative(d))) return true;
        }
        return false;
    }

    /** Случайный тик сосульки: в мороз растёт вниз, в оттепель отрывается и падает. */
    public static void tickIcicle(ServerLevel level, BlockPos pos, BlockState state, RandomSource r) {
        if (!Config.ICING.get()) {
            level.removeBlock(pos, false);
            return;
        }
        float t = TemperatureLogic.ambient(level, pos, 0.0F) + HeatSources.heatAround(level, Vec3.atCenterOf(pos));
        if (t > 1.0F) {
            // тает: нижняя сосулька падает
            BlockPos tip = pos;
            while (level.getBlockState(tip.below()).getBlock() instanceof net.harshwinter.block.IcicleBlock) tip = tip.below();
            if (r.nextInt(3) == 0) net.harshwinter.block.IcicleBlock.drop(level, tip);
            else level.sendParticles(ParticleTypes.DRIPPING_WATER, tip.getX() + 0.5, tip.getY(), tip.getZ() + 0.5, 1, 0, 0, 0, 0);
        } else if (t < 0.0F && state.getValue(net.harshwinter.block.IcicleBlock.TIP) && r.nextInt(3) == 0
                && level.getBlockState(pos.below()).isAir() && level.getBlockState(pos.below(2)).isAir()
                && net.harshwinter.block.IcicleBlock.length(level, pos) < net.harshwinter.block.IcicleBlock.MAX_LENGTH) {
            level.setBlock(pos.below(), ModBlocks.ICICLE.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    // ---------------------------------------------------------------- двери

    private static List<BlockPos> parts(Level level, BlockPos pos) {
        List<BlockPos> list = new ArrayList<>(2);
        list.add(pos);
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof DoorBlock) {
            list.add(s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below());
        }
        return list;
    }

    /** Дверь (люк, калитка) примёрзла: к ней прикреплена наледь. Проверяется и на клиенте. */
    public static boolean isFrozen(Level level, BlockPos pos) {
        for (BlockPos part : parts(level, pos)) {
            for (Direction d : Direction.values()) {
                BlockState n = level.getBlockState(part.relative(d));
                if (n.getBlock() instanceof RimeBlock && MultifaceBlock.hasFace(n, d.getOpposite())) return true;
            }
        }
        return false;
    }

    /** Заморозить дверь: наледь на её грани (с уличной стороны, если она есть). */
    public static boolean freezeDoor(ServerLevel level, BlockPos pos) {
        BlockPos best = null;
        Direction face = null;
        for (BlockPos part : parts(level, pos)) {
            for (Direction d : Direction.values()) {
                BlockPos n = part.relative(d);
                if (!level.getBlockState(n).isAir()) continue;
                if (best == null || level.canSeeSky(n)) {
                    best = n;
                    face = d.getOpposite();
                }
            }
        }
        return best != null && addRime(level, best, face);
    }

    public static void markUsed(Level level, BlockPos pos) {
        Map<Long, Long> m = DOOR_USED.computeIfAbsent(level, k -> new HashMap<>());
        for (BlockPos p : parts(level, pos)) m.put(p.asLong(), level.getGameTime());
        if (m.size() > 4096) m.clear();
    }

    /** Игрок открывает дверь: если она долго стояла на морозе — примерзает. */
    public static boolean tryFreezeOnUse(ServerLevel level, BlockPos pos) {
        if (!Config.ICING.get() || level.dimension() != Level.OVERWORLD) return false;
        Long used = DOOR_USED.getOrDefault(level, Map.of()).get(pos.asLong());
        if (used != null && level.getGameTime() - used < DOOR_IDLE) return false;
        float t = TemperatureLogic.ambient(level, pos, 0.0F) + HeatSources.heatAround(level, Vec3.atCenterOf(pos));
        if (t >= DOOR_TEMP) return false;
        if (level.random.nextFloat() > 0.6F + 0.3F * BlizzardManager.intensity(level)) return false;
        return freezeDoor(level, pos);
    }

    // ---------------------------------------------------------------- растопить

    public static boolean isHeatTool(ItemStack stack) {
        return stack.is(Items.TORCH) || stack.is(Items.SOUL_TORCH) || stack.is(Items.FLINT_AND_STEEL)
                || stack.is(Items.FIRE_CHARGE) || stack.is(Items.LANTERN) || stack.is(Items.LAVA_BUCKET);
    }

    public static boolean hasIceNear(Level level, BlockPos center) {
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof RimeBlock || isFrosted(s)) return true;
        }
        return false;
    }

    /** Растопить наледь и иней вокруг точки. @return сколько блоков оттаяло */
    public static int thawAround(Level level, BlockPos center, int radius) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof RimeBlock) {
                level.removeBlock(p, false);
                n++;
            } else if (isFrosted(s)) {
                thawGlass(level, p.immutable());
                n++;
            }
        }
        if (n > 0) {
            level.playSound(null, center, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.4F);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.CLOUD, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5,
                        8, 0.5, 0.5, 0.5, 0.01);
            }
        }
        return n;
    }

    private Icing() {}
}
