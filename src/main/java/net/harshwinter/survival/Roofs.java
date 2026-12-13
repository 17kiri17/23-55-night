package net.harshwinter.survival;

import net.harshwinter.Config;
import net.harshwinter.disaster.Structure;
import net.harshwinter.temperature.Shelter;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Снег на крыше. После метелей на крыше копится снег; если его не счищать лопатой,
 * слабая крыша (листва, шерсть, стекло, доски) прогибается, скрипит и проваливается вместе со снегом.
 * Брёвна держат больше, камень и кирпич — практически сколько угодно.
 */
public final class Roofs {
    private static final Map<Long, Long> WARNED = new HashMap<>();

    /** Сколько слоёв снега (8 = блок) выдерживает крыша из этого материала. */
    public static int capacity(BlockState roof) {
        return switch (Shelter.Material.of(roof)) {
            case LEAVES -> 2;
            case WOOL -> 4;
            case GLASS -> 6;
            case EARTH, ICE -> 8;
            case WOOD, OTHER -> 10;
            case SNOW -> 12;
            case LOG -> 14;
            case METAL -> 20;
            case STONE, BRICK -> 64;
        };
    }

    public record Load(BlockPos roof, int layers) {}

    /** Сколько снега лежит на крыше в этом столбце. null — здесь не крыша. */
    public static Load measure(ServerLevel level, BlockPos top) {
        BlockPos.MutableBlockPos p = top.mutable();
        int layers = 0;
        for (int i = 0; i < 6; i++) {
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.SNOW)) layers += s.getValue(SnowLayerBlock.LAYERS);
            else if (s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) layers += 8;
            else break;
            p.move(0, -1, 0);
        }
        if (layers == 0) return null;
        BlockPos roof = p.immutable();
        BlockState r = level.getBlockState(roof);
        if (r.isAir() || !level.getBlockState(roof.below()).isAir()) return null; // под крышей должна быть пустота
        if (!Structure.isTracked(level, roof) && !Icing.freezable(level, roof, r)) return null;
        return new Load(roof, layers);
    }

    /** Раз в 3 секунды проверить несколько крыш вокруг игрока. */
    public static void tick(ServerPlayer player) {
        if (!Config.ROOF_SNOW.get()) return;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) return;
        RandomSource r = level.random;
        for (int i = 0; i < 6; i++) {
            int x = player.getBlockX() + r.nextInt(33) - 16, z = player.getBlockZ() + r.nextInt(33) - 16;
            BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
            if (trySlide(level, top, r)) continue;
            check(level, top);
        }
    }

    /** @return true, если крыша провалилась */
    public static boolean check(ServerLevel level, BlockPos top) {
        Load load = measure(level, top);
        if (load == null) return false;
        int cap = capacity(level.getBlockState(load.roof()));
        if (load.layers() > cap) {
            collapse(level, load.roof());
            return true;
        }
        if (load.layers() * 4 >= cap * 3) {
            long now = level.getGameTime();
            Long last = WARNED.get(load.roof().asLong());
            if (last == null || now - last > 1200) {
                WARNED.put(load.roof().asLong(), now);
                if (WARNED.size() > 2048) WARNED.clear();
                level.playSound(null, load.roof(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.7F, 0.5F);
                for (ServerPlayer p : level.getPlayers(p -> p.blockPosition().closerThan(load.roof(), 12))) {
                    p.displayClientMessage(Component.translatable("message.harshwinter.roof_creak")
                            .withStyle(ChatFormatting.GOLD), true);
                }
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- лавина с крыши

    /** Снег на скате (ступенях крыши). Сходит, когда его много или в оттепель. */
    public static boolean trySlide(ServerLevel level, BlockPos top, RandomSource r) {
        BlockState s = level.getBlockState(top);
        if (!s.is(Blocks.SNOW)) return false;
        BlockState roof = level.getBlockState(top.below());
        if (!(roof.getBlock() instanceof StairBlock) || roof.getValue(StairBlock.HALF) != Half.BOTTOM) return false;
        int layers = s.getValue(SnowLayerBlock.LAYERS);
        float t = net.harshwinter.temperature.TemperatureLogic.ambient(level, top, 0.0F);
        float chance = layers >= 5 ? 0.5F : layers >= 2 && t > -3.0F ? 0.35F : 0.0F;
        if (chance <= 0.0F || r.nextFloat() > chance) return false;
        return slide(level, top) != null;
    }

    /**
     * Куда скатится снег с этой клетки ската: вниз по ступеням до края крыши.
     * @return точка у края, откуда снег падает вниз, или null, если скатиться некуда
     */
    public static BlockPos slideTarget(ServerLevel level, BlockPos snow) {
        BlockState roof = level.getBlockState(snow.below());
        if (!(roof.getBlock() instanceof StairBlock)) return null;
        Direction down = roof.getValue(StairBlock.FACING).getOpposite(); // ступени поднимаются в сторону FACING
        BlockPos c = snow;
        for (int i = 0; i < 16; i++) {
            BlockPos n = c.relative(down);
            if (!free(level, n)) return null; // упёрся в стену — лежит
            if (!free(level, n.below())) {
                c = n;                   // крыша продолжается на том же уровне
            } else if (!free(level, n.below(2))) {
                c = n.below();           // следующая ступень ската ниже
            } else {
                return n;                // край крыши — дальше пусто
            }
        }
        return null;
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.isAir() || s.is(Blocks.SNOW);
    }

    /** Снег съезжает с крыши и падает с края (может засыпать вход). @return где упал */
    public static BlockPos slide(ServerLevel level, BlockPos snow) {
        BlockState s = level.getBlockState(snow);
        if (!s.is(Blocks.SNOW)) return null;
        BlockPos target = slideTarget(level, snow);
        if (target == null) return null;
        int layers = s.getValue(SnowLayerBlock.LAYERS);
        level.removeBlock(snow, false);
        // захватывает снег по пути
        BlockState falling = layers >= 8 ? Blocks.SNOW_BLOCK.defaultBlockState()
                : Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.min(8, layers + 1));
        level.setBlock(target, falling, Block.UPDATE_ALL);
        FallingBlockEntity fb = FallingBlockEntity.fall(level, target, falling);
        fb.setHurtsEntities(0.5F, 4);
        level.playSound(null, target, SoundEvents.SNOW_BREAK, SoundSource.BLOCKS, 1.2F, 0.6F);
        for (ServerPlayer pl : level.getPlayers(x -> x.blockPosition().closerThan(target, 16))) {
            pl.displayClientMessage(Component.translatable("message.harshwinter.roof_avalanche")
                    .withStyle(ChatFormatting.WHITE), true);
            if (pl.getBoundingBox().inflate(0.5).contains(Vec3.atCenterOf(target.below(2)))
                    || pl.blockPosition().closerThan(target.below(2), 1.5)) {
                pl.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            }
        }
        return target;
    }

    /** Крыша проваливается: сам блок и снег над ним падают вниз. */
    public static void collapse(ServerLevel level, BlockPos roof) {
        List<BlockPos> column = new ArrayList<>();
        BlockPos p = roof;
        while (column.size() < 8) {
            BlockState s = level.getBlockState(p);
            if (s.isAir()) break;
            column.add(p);
            p = p.above();
        }
        Structure.untrack(level, roof);
        for (BlockPos c : column) {
            BlockState s = level.getBlockState(c);
            if (s.is(Blocks.SNOW) || s.is(Blocks.POWDER_SNOW)) s = Blocks.SNOW_BLOCK.defaultBlockState();
            FallingBlockEntity fb = FallingBlockEntity.fall(level, c, s);
            fb.setHurtsEntities(1.0F, 10);
        }
        level.playSound(null, roof, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.2F, 0.6F);
        for (ServerPlayer pl : level.getPlayers(x -> x.blockPosition().closerThan(roof, 24))) {
            pl.displayClientMessage(Component.translatable("message.harshwinter.roof_collapse")
                    .withStyle(ChatFormatting.RED), true);
        }
        // соседние блоки крыши могли остаться без опоры
        if (Config.STRUCTURAL_COLLAPSE.get()) Structure.check(level, roof);
    }

    private Roofs() {}
}
