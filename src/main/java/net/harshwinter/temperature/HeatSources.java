package net.harshwinter.temperature;

import net.harshwinter.block.HeaterBlock;
import net.harshwinter.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Блоки, которые греют.
 * heat/radius — тепло рядом с источником на улице (°C в центре, затухает к краю радиуса).
 * power — мощность обогрева помещения: сколько «единиц тепла» источник отдаёт в комнату.
 * Чем больше комната, тем больше нужно мощности.
 */
public final class HeatSources {
    public record Source(float heat, float radius, float power) {}

    private static final int SCAN_RADIUS = 8;
    private static final float MAX_TOTAL_HEAT = 40.0F;
    private static Map<Block, Source> sources;

    private static Map<Block, Source> sources() {
        if (sources == null) {
            Map<Block, Source> m = new IdentityHashMap<>();
            m.put(ModBlocks.COOLER.get(), new Source(-14.0F, 6.0F, -110.0F));
            m.put(ModBlocks.GREAT_STOVE.get(), new Source(26.0F, 8.0F, HeaterBlock.GREAT_STOVE_POWER));
            m.put(ModBlocks.HEATER.get(), new Source(20.0F, 7.0F, HeaterBlock.HEATER_POWER));
            m.put(Blocks.CAMPFIRE, new Source(14.0F, 6.0F, 40.0F));
            m.put(Blocks.SOUL_CAMPFIRE, new Source(9.0F, 5.0F, 25.0F));
            m.put(Blocks.FIRE, new Source(10.0F, 4.0F, 25.0F));
            m.put(Blocks.SOUL_FIRE, new Source(6.0F, 4.0F, 15.0F));
            m.put(Blocks.LAVA, new Source(12.0F, 4.0F, 50.0F));
            m.put(Blocks.LAVA_CAULDRON, new Source(10.0F, 3.5F, 40.0F));
            m.put(Blocks.MAGMA_BLOCK, new Source(4.0F, 2.5F, 10.0F));
            m.put(Blocks.FURNACE, new Source(7.0F, 4.0F, 18.0F));
            m.put(Blocks.BLAST_FURNACE, new Source(8.0F, 4.0F, 22.0F));
            m.put(Blocks.SMOKER, new Source(6.0F, 4.0F, 15.0F));
            m.put(Blocks.TORCH, new Source(2.5F, 3.0F, 3.0F));
            m.put(Blocks.WALL_TORCH, new Source(2.5F, 3.0F, 3.0F));
            m.put(Blocks.SOUL_TORCH, new Source(1.0F, 2.0F, 1.0F));
            m.put(Blocks.SOUL_WALL_TORCH, new Source(1.0F, 2.0F, 1.0F));
            m.put(Blocks.LANTERN, new Source(3.0F, 3.0F, 4.0F));
            m.put(Blocks.SOUL_LANTERN, new Source(1.5F, 2.5F, 2.0F));
            m.put(Blocks.JACK_O_LANTERN, new Source(2.0F, 3.0F, 3.0F));
            sources = m;
        }
        return sources;
    }

    /** Источник тепла для этого блока или null (не греет / не горит). */
    public static Source sourceOf(BlockState state) {
        Source s = sources().get(state.getBlock());
        if (s == null && state.is(BlockTags.CANDLES)) {
            int n = state.getValue(BlockStateProperties.CANDLES);
            s = new Source(0.7F * n, 2.0F, n);
        }
        if (s == null) return null;
        if (state.hasProperty(BlockStateProperties.LIT) && !state.getValue(BlockStateProperties.LIT)) return null;
        return s;
    }

    /** Можно ли нагреть грелку об этот блок. */
    public static boolean canHeatBottle(BlockState state) {
        if (state.is(Blocks.LAVA) || state.is(Blocks.LAVA_CAULDRON) || state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.MAGMA_BLOCK)) {
            return true;
        }
        boolean litBlock = state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)
                || state.getBlock() instanceof HeaterBlock || state.is(Blocks.FURNACE)
                || state.is(Blocks.SMOKER) || state.is(Blocks.BLAST_FURNACE);
        return litBlock && state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT);
    }

    /** Тепло от блоков рядом с точкой (°C), с затуханием по расстоянию. */
    public static float heatAround(Level level, Vec3 center) {
        BlockPos origin = BlockPos.containing(center);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        float total = 0.0F;
        for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
            for (int dy = -SCAN_RADIUS + 3; dy <= SCAN_RADIUS - 3; dy++) {
                for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                    p.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    BlockState state = level.getBlockState(p);
                    if (state.isAir()) continue;
                    Source s = sourceOf(state);
                    if (s == null) continue;
                    double dist = Math.sqrt(center.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
                    if (dist >= s.radius()) continue;
                    total += s.heat() * (float) (1.0 - dist / s.radius());
                    if (total >= MAX_TOTAL_HEAT) return MAX_TOTAL_HEAT;
                    if (total <= -30.0F) return -30.0F;
                }
            }
        }
        return total;
    }

    public static float heatAround(Level level, Player player) {
        return heatAround(level, player.position().add(0, 0.9, 0));
    }

    /** Факел или фонарь в руке слегка греет. */
    public static float heldItemHeat(Player player) {
        return Math.max(heldHeat(player.getMainHandItem()), heldHeat(player.getOffhandItem()));
    }

    private static float heldHeat(ItemStack stack) {
        if (stack.is(Items.TORCH) || stack.is(Items.LANTERN)) return 2.0F;
        if (stack.is(Items.SOUL_TORCH) || stack.is(Items.SOUL_LANTERN)) return 1.0F;
        if (stack.is(Items.LAVA_BUCKET)) return 3.0F;
        return 0.0F;
    }

    private HeatSources() {}
}
