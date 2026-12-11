package net.harshwinter.farming;

import net.harshwinter.Config;
import net.harshwinter.HarshWinter;
import net.harshwinter.temperature.HeatSources;
import net.harshwinter.temperature.Room;
import net.harshwinter.temperature.Seasons;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Рост растений по сезонам и температуре.
 * На улице растение растёт только в свои сезоны (теги harshwinter:grows_in/*) и если вокруг не холоднее +4 °C.
 * Осенью растёт вдвое медленнее. В теплице (замкнутое помещение со стеклянной крышей) или в
 * отапливаемом помещении — в любой сезон, если там хотя бы +12 °C.
 * Растения без сезонных тегов (из других модов) растут как обычно, но тоже боятся холода.
 */
public final class CropClimate {
    public static final float MIN_OUTDOOR = 4.0F;
    public static final float MIN_INDOOR = 12.0F;

    private static TagKey<Block> tag(String season) {
        return TagKey.create(Registries.BLOCK, HarshWinter.id("grows_in/" + season));
    }

    private static final TagKey<Block> SPRING = tag("spring");
    private static final TagKey<Block> SUMMER = tag("summer");
    private static final TagKey<Block> AUTUMN = tag("autumn");
    private static final TagKey<Block> WINTER = tag("winter");

    public enum Verdict { GROW, SLOW, NO_SEASON, TOO_COLD, FROST }

    public record Info(Verdict verdict, float temperature, boolean greenhouse) {}

    private static boolean hasSeasonTags(BlockState state) {
        return state.is(SPRING) || state.is(SUMMER) || state.is(AUTUMN) || state.is(WINTER);
    }

    private static boolean growsIn(BlockState state, Seasons.Season season) {
        if (!hasSeasonTags(state)) return true;
        return switch (season) {
            case SPRING -> state.is(SPRING);
            case SUMMER -> state.is(SUMMER);
            case AUTUMN -> state.is(AUTUMN);
            case WINTER -> state.is(WINTER);
        };
    }

    public static Info evaluate(Level level, BlockPos pos, BlockState state) {
        if (level.dimensionType().ultraWarm()) return new Info(Verdict.GROW, 30.0F, false);

        Room.Result room = Room.analyze(level, pos);
        if (room.enclosed()) {
            // Теплица: днём солнце через стекло сильно греет
            float sun = room.isGreenhouse() && level.isDay() ? 12.0F * room.glassRoof() : 0.0F;
            float t = TemperatureLogic.ambient(level, pos, room.insulation()) + room.heating() + sun;
            boolean warm = t >= MIN_INDOOR;
            return new Info(warm ? Verdict.GROW : Verdict.TOO_COLD, t, room.isGreenhouse());
        }

        float t = TemperatureLogic.ambient(level, pos, 0.0F) + HeatSources.heatAround(level, Vec3.atCenterOf(pos));
        Seasons.Season season = Seasons.season(level);
        if (t < -5.0F && Config.FROST_KILLS_CROPS.get()) return new Info(Verdict.FROST, t, false);
        if (!growsIn(state, season)) return new Info(Verdict.NO_SEASON, t, false);
        if (t < MIN_OUTDOOR) return new Info(Verdict.TOO_COLD, t, false);
        return new Info(season == Seasons.Season.AUTUMN ? Verdict.SLOW : Verdict.GROW, t, false);
    }

    /** Применить заморозок: у обычных посевов сбрасывается рост. @return true, если растение пострадало. */
    public static boolean applyFrost(Level level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof CropBlock crop && crop.getAge(state) > 0) {
            level.setBlock(pos, crop.getStateForAge(Math.max(0, crop.getAge(state) - 2)), Block.UPDATE_ALL);
            return true;
        }
        return false;
    }

    public static Component describe(Info info) {
        String key = "crop.harshwinter." + info.verdict().name().toLowerCase(java.util.Locale.ROOT);
        return Component.translatable(key, String.format("%+.0f", info.temperature()));
    }

    private CropClimate() {}
}
