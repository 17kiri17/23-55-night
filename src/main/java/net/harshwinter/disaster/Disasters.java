package net.harshwinter.disaster;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.harshwinter.Config;
import net.harshwinter.network.DisasterPayload;
import net.harshwinter.temperature.Seasons;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Стихийные бедствия. Раз в несколько дней случается одно из них (зависит от сезона и местности):
 * <ul>
 * <li><b>Гроза</b> — молнии бьют часто и в самые высокие точки, поджигают дерево.</li>
 * <li><b>Ураган</b> — ветер сносит с ног, срывает слабые блоки (земля, песок, стекло, листва, шерсть;
 *     сильный ураган — и брёвна) и швыряет их обломками.</li>
 * <li><b>Землетрясение</b> — трясёт, рушит непрочные постройки (сила 1–3: земля → дерево → даже кирпич трескается),
 *     постройки без опоры складываются.</li>
 * <li><b>Цунами</b> — у моря: вода сначала отступает (предупреждение), затем волна заливает берег и
 *     смывает непрочные постройки, потом уходит.</li>
 * </ul>
 * Камень, кирпич, обсидиан и т.п. выдерживают почти всё — стройте из прочного.
 */
public final class Disasters {

    public enum Type {
        NONE("none"), THUNDERSTORM("thunderstorm"), HURRICANE("hurricane"), EARTHQUAKE("earthquake"), TSUNAMI("tsunami");
        public final String key;

        Type(String key) {
            this.key = key;
        }

        public static Type byId(int i) {
            Type[] v = values();
            return v[Math.floorMod(i, v.length)];
        }
    }

    private static final int WARNING = 20 * 30;
    private static final int RADIUS = 28;

    public static class Data extends SavedData {
        public static final String NAME = "harshwinter_disasters";
        int type;
        int power = 1;
        int remaining;
        int duration;
        int warning;
        int cooldown = -1;
        final LongArrayList flood = new LongArrayList();

        static Factory<Data> factory() {
            return new Factory<>(Data::new, Data::load, null);
        }

        static Data load(CompoundTag t, HolderLookup.Provider r) {
            Data d = new Data();
            d.type = t.getInt("Type");
            d.power = Math.max(1, t.getInt("Power"));
            d.remaining = t.getInt("Remaining");
            d.duration = t.getInt("Duration");
            d.warning = t.getInt("Warning");
            d.cooldown = t.contains("Cooldown") ? t.getInt("Cooldown") : -1;
            for (long l : t.getLongArray("Flood")) d.flood.add(l);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
            t.putInt("Type", type);
            t.putInt("Power", power);
            t.putInt("Remaining", remaining);
            t.putInt("Duration", duration);
            t.putInt("Warning", warning);
            t.putInt("Cooldown", cooldown);
            t.putLongArray("Flood", flood.toLongArray());
            return t;
        }

        public Type active() {
            return remaining > 0 ? Type.byId(type) : Type.NONE;
        }
    }

    /** Клиент: что сейчас происходит. */
    public static Type clientType = Type.NONE;
    public static float clientIntensity = 0.0F;

    public static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Data.factory(), Data.NAME);
    }

    // ================================================================ запуск

    public static void start(ServerLevel level, Type type, int power, int seconds) {
        Data d = data(level);
        d.type = type.ordinal();
        d.power = Mth.clamp(power, 1, 3);
        d.duration = seconds * 20;
        d.remaining = d.duration;
        d.warning = type == Type.TSUNAMI ? WARNING : 0;
        d.setDirty();
        if (type == Type.THUNDERSTORM) level.setWeatherParameters(0, d.duration + 200, true, true);
        if (type == Type.TSUNAMI) {
            broadcast(level, Component.translatable("disaster.harshwinter.tsunami_warning").withStyle(ChatFormatting.RED));
        } else {
            broadcast(level, Component.translatable("disaster.harshwinter.start." + type.key, d.power).withStyle(ChatFormatting.RED));
        }
        sync(level, d);
    }

    public static void stop(ServerLevel level) {
        Data d = data(level);
        d.remaining = Math.min(d.remaining, 1);
        d.warning = 0;
        d.setDirty();
    }

    private static void broadcast(ServerLevel level, Component c) {
        for (ServerPlayer p : level.players()) p.displayClientMessage(c, false);
    }

    private static void sync(ServerLevel level, Data d) {
        float intensity = d.remaining <= 0 || d.warning > 0 ? 0.0F
                : Math.min(1.0F, Math.min((d.duration - d.remaining) / 200.0F, d.remaining / 200.0F)) * (0.5F + d.power / 6.0F);
        net.harshwinter.network.ModNetwork.sendToDimension(level, new DisasterPayload((byte) d.active().ordinal(), intensity));
    }

    public static void syncTo(ServerPlayer p) {
        if (p.level() instanceof ServerLevel l && l.dimension() == Level.OVERWORLD) {
            Data d = data(l);
            net.harshwinter.network.ModNetwork.send(p, new DisasterPayload((byte) d.active().ordinal(), d.remaining > 0 ? 0.8F : 0.0F));
        }
    }

    private static boolean nearOcean(ServerLevel level, BlockPos p) {
        for (int dx = -64; dx <= 64; dx += 32)
            for (int dz = -64; dz <= 64; dz += 32)
                if (level.getBiome(p.offset(dx, 0, dz)).is(BiomeTags.IS_OCEAN)) return true;
        return false;
    }

    private static Type roll(ServerLevel level, RandomSource r) {
        boolean coast = false;
        for (ServerPlayer p : level.players()) if (nearOcean(level, p.blockPosition())) coast = true;
        float x = r.nextFloat();
        Type t = switch (Seasons.season(level)) {
            case SUMMER -> x < 0.45F ? Type.THUNDERSTORM : x < 0.7F ? Type.HURRICANE : x < 0.9F ? Type.EARTHQUAKE : Type.TSUNAMI;
            case AUTUMN -> x < 0.4F ? Type.HURRICANE : x < 0.7F ? Type.THUNDERSTORM : x < 0.9F ? Type.EARTHQUAKE : Type.TSUNAMI;
            case WINTER -> x < 0.7F ? Type.EARTHQUAKE : Type.TSUNAMI;
            case SPRING -> x < 0.5F ? Type.THUNDERSTORM : x < 0.8F ? Type.EARTHQUAKE : Type.HURRICANE;
        };
        if (t == Type.TSUNAMI && !coast) t = Type.EARTHQUAKE;
        return t;
    }

    // ================================================================ тик

    /** Каждый тик Верхнего мира. */
    public static void tick(ServerLevel level) {
        Data d = data(level);
        RandomSource r = level.getRandom();

        // вода после цунами уходит
        if (d.active() != Type.TSUNAMI && !d.flood.isEmpty()) {
            for (int i = 0; i < 30 && !d.flood.isEmpty(); i++) {
                BlockPos p = BlockPos.of(d.flood.removeLong(d.flood.size() - 1));
                if (level.isLoaded(p) && level.getBlockState(p).is(Blocks.WATER)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            d.setDirty();
        }

        if (d.remaining <= 0) {
            if (!Config.DISASTERS.get() || level.players().isEmpty()) return;
            if (d.cooldown < 0) d.cooldown = nextCooldown(r);
            if (--d.cooldown <= 0) {
                d.cooldown = nextCooldown(r);
                Type t = roll(level, r);
                int power = 1 + r.nextInt(3);
                start(level, t, power, t == Type.THUNDERSTORM ? 180 + r.nextInt(180) : t == Type.HURRICANE ? 90 + r.nextInt(90)
                        : t == Type.EARTHQUAKE ? 15 + power * 8 : 40);
            }
            if (level.getGameTime() % 200 == 0) d.setDirty();
            return;
        }

        if (d.warning > 0) {
            d.warning--;
            if (d.warning == 0) {
                broadcast(level, Component.translatable("disaster.harshwinter.start.tsunami").withStyle(ChatFormatting.DARK_RED));
                sync(level, d);
            }
            d.setDirty();
            return;
        }

        d.remaining--;
        d.setDirty();
        if (level.getGameTime() % 20 == 0 || d.remaining == 0) sync(level, d);
        if (d.remaining == 0) {
            broadcast(level, Component.translatable("disaster.harshwinter.end").withStyle(ChatFormatting.GRAY));
            return;
        }

        Type t = d.active();
        for (ServerPlayer p : level.players()) {
            switch (t) {
                case THUNDERSTORM -> thunder(level, p, r);
                case HURRICANE -> hurricane(level, p, r, d.power);
                case EARTHQUAKE -> earthquake(level, p, r, d.power);
                case TSUNAMI -> tsunami(level, p, r, d);
                default -> {}
            }
        }
    }

    private static int nextCooldown(RandomSource r) {
        int a = Config.DISASTER_MIN_INTERVAL.get(), b = Config.DISASTER_MAX_INTERVAL.get();
        return Math.min(a, b) + r.nextInt(Math.abs(b - a) + 1);
    }

    // ================================================================ гроза

    private static void thunder(ServerLevel level, ServerPlayer p, RandomSource r) {
        if (level.getGameTime() % 30 != 0 || r.nextFloat() > 0.45F) return;
        // бьёт в самую высокую точку из нескольких случайных
        BlockPos best = null;
        for (int i = 0; i < 6; i++) {
            int x = p.getBlockX() + r.nextInt(80) - 40, z = p.getBlockZ() + r.nextInt(80) - 40;
            BlockPos c = new BlockPos(x, 0, z);
            if (!level.hasChunkAt(c)) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, c);
            if (best == null || top.getY() > best.getY()) best = top;
        }
        if (best == null) return;
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(Vec3.atBottomCenterOf(best));
        level.addFreshEntity(bolt);
        // удар разбивает непрочный блок, в который попал
        BlockPos hit = best.below();
        if (Config.DISASTER_DAMAGE.get()) damageBlock(level, hit, 1.5F, null);
    }

    // ================================================================ ураган

    public static Vec3 windDirection(Level level) {
        double a = (level.getGameTime() / 1800.0) * Math.PI * 2;
        return new Vec3(Math.cos(a), 0, Math.sin(a));
    }

    /** Порог прочности блоков (сопротивление взрыву), которые ураган срывает. */
    public static float hurricaneThreshold(int power) {
        return power >= 3 ? 2.6F : power == 2 ? 1.6F : 1.0F;
    }

    private static void hurricane(ServerLevel level, ServerPlayer p, RandomSource r, int power) {
        Vec3 wind = windDirection(level);
        // сносит существ под открытым небом
        if (level.getGameTime() % 2 == 0) {
            AABB box = p.getBoundingBox().inflate(32);
            for (Entity e : level.getEntities((Entity) null, box, e -> e instanceof LivingEntity || e instanceof ItemEntity
                    || e instanceof FallingBlockEntity)) {
                if (e instanceof Player) continue; // игрока толкает его клиент
                if (!level.canSeeSky(e.blockPosition().above())) continue;
                e.push(wind.x * 0.03 * power, 0.0, wind.z * 0.03 * power);
            }
        }
        if (level.getGameTime() % 40 == 0 && level.canSeeSky(p.blockPosition().above())) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, power - 1, true, false, true));
        }
        if (!Config.DISASTER_DAMAGE.get() || level.getGameTime() % 5 != 0) return;
        float threshold = hurricaneThreshold(power);
        for (int i = 0; i < 3 + power * 2; i++) {
            int x = p.getBlockX() + r.nextInt(RADIUS * 2 + 1) - RADIUS, z = p.getBlockZ() + r.nextInt(RADIUS * 2 + 1) - RADIUS;
            BlockPos c = new BlockPos(x, 0, z);
            if (!level.hasChunkAt(c)) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, c).below(r.nextInt(3) + 1 - 1);
            windDamage(level, top, threshold, wind.scale(0.4 + 0.2 * power));
        }
    }

    /** Ураган пытается сорвать блок. @return true, если сорвал. */
    public static boolean windDamage(ServerLevel level, BlockPos pos, float threshold, Vec3 throwVelocity) {
        BlockState s = level.getBlockState(pos);
        if (s.isAir()) return false;
        // ветер срывает только то, что открыто ветру сверху или с боков
        boolean exposed = level.getBlockState(pos.above()).isAir();
        for (Direction d : Direction.Plane.HORIZONTAL) if (level.getBlockState(pos.relative(d)).isAir()) exposed = true;
        if (!exposed) return false;
        return damageBlock(level, pos, threshold, throwVelocity);
    }

    /** Разрушить блок, если он слабее порога. Обломок летит, если задана скорость. */
    public static boolean damageBlock(ServerLevel level, BlockPos pos, float threshold, Vec3 throwVelocity) {
        BlockState s = level.getBlockState(pos);
        if (s.isAir() || !s.getFluidState().isEmpty()) return false;
        float res = s.getBlock().getExplosionResistance();
        if (res >= threshold || s.getDestroySpeed(level, pos) < 0) return false;
        if (s.hasBlockEntity() || throwVelocity == null || !s.isCollisionShapeFullBlock(level, pos)) {
            level.destroyBlock(pos, level.random.nextFloat() < 0.3F);
        } else {
            FallingBlockEntity fb = FallingBlockEntity.fall(level, pos, s);
            fb.setDeltaMovement(throwVelocity.x, 0.25, throwVelocity.z);
            fb.setHurtsEntities(1.0F, 4);
            fb.dropItem = level.random.nextFloat() < 0.5F;
        }
        Structure.untrack(level, pos);
        Structure.check(level, pos);
        return true;
    }

    // ================================================================ землетрясение

    /** Порог прочности для землетрясения силы 1–3. */
    public static float quakeThreshold(int power) {
        return power >= 3 ? 4.0F : power == 2 ? 2.6F : 1.0F;
    }

    private static void earthquake(ServerLevel level, ServerPlayer p, RandomSource r, int power) {
        if (level.getGameTime() % 40 == 0) {
            level.playSound(null, p.blockPosition(), SoundEvents.WARDEN_EMERGE, SoundSource.AMBIENT, 0.6F + 0.3F * power, 0.4F);
            if (p.onGround() && r.nextInt(3) == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, power - 1, true, false, true));
            }
        }
        if (!Config.DISASTER_DAMAGE.get() || level.getGameTime() % 4 != 0) return;
        float threshold = quakeThreshold(power);
        for (int i = 0; i < 2 + power * 2; i++) {
            BlockPos pos = p.blockPosition().offset(r.nextInt(RADIUS * 2 + 1) - RADIUS, r.nextInt(17) - 4,
                    r.nextInt(RADIUS * 2 + 1) - RADIUS);
            if (!level.isLoaded(pos)) continue;
            BlockState s = level.getBlockState(pos);
            if (Structure.isTracked(level, pos)) {
                // постройки трясёт сильнее всего
                if (r.nextFloat() < 0.5F) damageBlock(level, pos, threshold, Vec3.ZERO);
            } else if ((s.is(Blocks.GRAVEL) || s.is(Blocks.SAND) || s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT))
                    && level.getBlockState(pos.below()).isAir()) {
                FallingBlockEntity.fall(level, pos, s); // осыпи и обвалы в пещерах
            }
        }
    }

    // ================================================================ цунами

    private static void tsunami(ServerLevel level, ServerPlayer p, RandomSource r, Data d) {
        if (level.getGameTime() % 3 != 0) return;
        int sea = level.getSeaLevel();
        int height = 2 + d.power * 2; // волна до 4–8 блоков над морем
        for (int i = 0; i < 6; i++) {
            int x = p.getBlockX() + r.nextInt(81) - 40, z = p.getBlockZ() + r.nextInt(81) - 40;
            BlockPos c = new BlockPos(x, 0, z);
            if (!level.hasChunkAt(c)) continue;
            if (!nearOcean(level, c) && !level.getBiome(c).is(BiomeTags.IS_BEACH)) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c);
            if (top.getY() > sea + height || top.getY() < sea - 1) continue;
            for (int y = top.getY(); y <= sea + height - 1; y++) {
                BlockPos w = new BlockPos(x, y, z);
                BlockState s = level.getBlockState(w);
                if (!s.isAir()) {
                    if (Config.DISASTER_DAMAGE.get()) damageBlock(level, w, 2.6F, null);
                    if (!level.getBlockState(w).isAir()) continue;
                }
                level.setBlock(w, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                d.flood.add(w.asLong());
            }
        }
        if (level.getGameTime() % 60 == 0) {
            level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.AMBIENT, 2.0F, 0.5F);
        }
    }

    private Disasters() {}
}
