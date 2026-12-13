package net.harshwinter.survival;

import net.harshwinter.Config;
import net.harshwinter.temperature.ClientTemperature;
import net.harshwinter.temperature.HeatSources;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Промёрзшая земля. В мороз верхний слой земли, песка и гравия становится твёрдым как камень:
 * копать его втрое-вчетверо дольше (киркой — вдвое), вспахать мотыгой нельзя.
 * Отогреть землю можно костром или печью рядом. В шахте (глубже 3 блоков от поверхности) земля не мёрзнет.
 */
public final class FrozenGround {
    public static final float FREEZE_TEMP = -3.0F;
    private static final Map<UUID, Float> AMBIENT = new HashMap<>();

    /** Сервер: последняя температура улицы вокруг игрока. */
    public static void remember(Player player, float ambient) {
        AMBIENT.put(player.getUUID(), ambient);
    }

    /** Температура вокруг игрока — одинаково на сервере и клиенте (клиент получает её раз в секунду). */
    private static float ambient(Player player) {
        if (player.level().isClientSide) return ClientTemperature.ambient;
        return AMBIENT.getOrDefault(player.getUUID(), 10.0F);
    }

    public static boolean isSoil(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY)
                || s.is(Blocks.FARMLAND) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.MUD);
    }

    /** Промёрз ли этот блок земли при такой температуре воздуха. */
    public static boolean isFrozen(Level level, BlockPos pos, BlockState s, float ambient) {
        if (!Config.FROZEN_GROUND.get() || ambient >= FREEZE_TEMP || !isSoil(s)) return false;
        // промерзают только верхние 3 блока: считаем, сколько земли/камня/снега лежит сверху
        BlockPos.MutableBlockPos p = pos.mutable();
        for (int i = 0; i < 3; i++) {
            p.move(net.minecraft.core.Direction.UP);
            BlockState above = level.getBlockState(p);
            boolean ground = isSoil(above) || net.harshwinter.temperature.TemperatureLogic.isNaturalGround(above)
                    || above.is(Blocks.SNOW_BLOCK) || above.is(Blocks.POWDER_SNOW);
            if (!ground) break;
            if (i == 2) return false; // глубже промерзания
        }
        return HeatSources.heatAround(level, Vec3.atCenterOf(pos)) < 6.0F;
    }

    public static boolean isFrozen(Player player, BlockPos pos, BlockState s) {
        return isFrozen(player.level(), pos, s, ambient(player));
    }

    /** Во сколько раз медленнее копать: лопатой и руками — в 4 раза, киркой — в 2. */
    public static float slowdown(ItemStack tool) {
        return tool.is(ItemTags.PICKAXES) ? 0.5F : 0.25F;
    }

    private FrozenGround() {}
}
