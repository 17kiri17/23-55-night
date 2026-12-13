package net.harshwinter.temperature;

import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.network.ModNetwork;
import net.harshwinter.network.WindPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Ветер. Направление и сила медленно меняются, в бурю ветер усиливается.
 * На открытом месте ветер выдувает тепло (ветро-холодовой индекс), за стеной или холмом — тише.
 * Стены дома с наветренной стороны теряют больше тепла (двойная стена — нет).
 * В бурю за препятствиями наметает сугробы.
 */
public final class Wind {
    /** Сила 1.0 = 20 м/с. */
    public static final float MAX_SPEED = 20.0F;
    /** Ветер на открытом месте холодит до −8° при силе 1. */
    public static final float CHILL = 8.0F;

    public static float clientAngle = 0.0F;
    public static float clientStrength = 0.0F;

    private static float hash(long seed, int k) {
        long x = seed * 0x9E3779B97F4A7C15L + k * 0xBF58476D1CE4E5B9L;
        x ^= x >>> 31;
        return (x & 0xFFFF) / 65535.0F * Mth.TWO_PI;
    }

    private static long seed(Level level) {
        return level instanceof ServerLevel s ? s.getSeed() : 0L;
    }

    /** Куда дует ветер (угол в радианах). */
    public static float angle(Level level) {
        if (level.isClientSide) return clientAngle;
        double t = level.getGameTime() / 24000.0;
        long s = seed(level);
        return (float) (Math.sin(t * 0.9 + hash(s, 1)) * 2.2 + Math.sin(t * 2.3 + hash(s, 2)) + hash(s, 3));
    }

    /** Сила ветра 0..1. */
    public static float strength(Level level) {
        if (level.isClientSide) return clientStrength;
        if (level.dimension() != Level.OVERWORLD) return 0.0F;
        double t = level.getGameTime() / 24000.0;
        long s = seed(level);
        float base = (float) (0.25 + 0.18 * Math.sin(t * 3.1 + hash(s, 4)) + 0.1 * Math.sin(t * 7.7 + hash(s, 5)));
        if (level.isThundering()) base += 0.2F;
        else if (level.isRaining()) base += 0.1F;
        return Mth.clamp(base + 0.55F * BlizzardManager.intensity(level), 0.05F, 1.0F);
    }

    /** Вектор, куда дует ветер (длина 1). */
    public static Vec3 blow(float angle) {
        return new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }

    public static Vec3 blow(Level level) {
        return blow(angle(level));
    }

    /** Есть ли с наветренной стороны (откуда дует) стена, холм или дерево в 4 блоках. */
    public static boolean isSheltered(Level level, BlockPos head, Vec3 blow) {
        for (int i = 1; i <= 4; i++) {
            BlockPos p = BlockPos.containing(head.getX() + 0.5 - blow.x * i, head.getY() + 0.5, head.getZ() + 0.5 - blow.z * i);
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && (s.isCollisionShapeFullBlock(level, p) || s.is(net.minecraft.tags.BlockTags.LEAVES))) return true;
        }
        return false;
    }

    /** Насколько ветер холодит на открытом месте, °C (отрицательное). */
    public static float chill(float strength, boolean sheltered) {
        return -CHILL * strength * (sheltered ? 0.25F : 1.0F);
    }

    /** Множитель утепления стены дома: с наветренной стороны тепло выдувает сильнее. */
    public static float wallFactor(Level level, Direction wallSide) {
        if (wallSide.getAxis() == Direction.Axis.Y || level.isClientSide) return 1.0F;
        Vec3 b = blow(level);
        // стена «смотрит» туда, откуда дует ветер
        double facing = -(wallSide.getStepX() * b.x + wallSide.getStepZ() * b.z);
        if (facing <= 0.5) return 1.0F;
        return 1.0F - 0.3F * strength(level);
    }

    /** Название направления, ОТКУДА дует ветер (для HUD): 0 = север, 1 = северо-восток … 7 = северо-запад. */
    public static int fromOctant(float angle) {
        Vec3 b = blow(angle);
        double fx = -b.x, fz = -b.z; // откуда дует; север — это −Z, восток — +X
        double theta = Math.atan2(fx, -fz);
        return Math.floorMod((int) Math.round(theta / (Math.PI / 4)), 8);
    }

    // ---------------------------------------------------------------- сервер

    /** Раз в 5 секунд: отправить ветер игроку; в бурю наметает сугробы за препятствиями. */
    public static void tick(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        float st = strength(level);
        ModNetwork.send(player, new WindPayload(angle(level), st));
        if (BlizzardManager.intensity(level) < 0.3F) return;
        Vec3 b = blow(level);
        RandomSource r = level.random;
        for (int i = 0; i < 10; i++) {
            int x = player.getBlockX() + r.nextInt(33) - 16, z = player.getBlockZ() + r.nextInt(33) - 16;
            drift(level, x, z, b);
        }
    }

    /** Сугроб: снег копится с подветренной стороны препятствия. @return true, если добавился слой */
    public static boolean drift(ServerLevel level, int x, int z, Vec3 b) {
        BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        BlockState here = level.getBlockState(top);
        int ux = x - (int) Math.round(b.x), uz = z - (int) Math.round(b.z);
        if (ux == x && uz == z) return false;
        int upwindTop = level.getHeight(Heightmap.Types.MOTION_BLOCKING, ux, uz);
        if (upwindTop <= top.getY()) return false; // нет препятствия с наветренной стороны
        if (here.is(Blocks.SNOW)) {
            int l = here.getValue(SnowLayerBlock.LAYERS);
            if (l >= 7) return false;
            level.setBlock(top, here.setValue(SnowLayerBlock.LAYERS, l + 1), Block.UPDATE_CLIENTS);
            return true;
        }
        if (here.isAir() && Blocks.SNOW.defaultBlockState().canSurvive(level, top)) {
            level.setBlock(top, Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
            return true;
        }
        return false;
    }

    private Wind() {}
}
