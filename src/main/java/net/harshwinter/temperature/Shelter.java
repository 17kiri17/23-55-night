package net.harshwinter.temperature;

import net.harshwinter.HarshWinter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Определяет, находится ли игрок в укрытии и насколько хорошо оно держит тепло.
 * Из позиции игрока «пускаются лучи» во все стороны и вверх. Чем больше лучей упёрлось в стены
 * и чем лучше материал стен — тем теплее. Материалы задаются тегами блоков
 * data/harshwinter/tags/block/insulation/*.json — их можно менять датапаком.
 */
public final class Shelter {

    public enum Material {
        // insulation — как стены держат тепло (0..1); warmUp — за сколько секунд комната прогревается
        // (тепловая масса: камень и кирпич греются долго, но и остывают медленно).
        BRICK("brick", 0.95F, 120.0F),
        STONE("stone", 0.80F, 150.0F),
        WOOL("wool", 0.70F, 15.0F),
        LOG("log", 0.65F, 40.0F),
        SNOW("snow", 0.60F, 60.0F),
        WOOD("wood", 0.55F, 20.0F),
        EARTH("earth", 0.55F, 120.0F),
        OTHER("other", 0.50F, 60.0F),
        METAL("metal", 0.25F, 20.0F),
        GLASS("glass", 0.25F, 10.0F),
        ICE("ice", 0.15F, 40.0F),
        LEAVES("leaves", 0.10F, 5.0F);

        public final String key;
        public final float insulation;
        public final float warmUp;
        public final TagKey<Block> tag;

        Material(String key, float insulation, float warmUp) {
            this.key = key;
            this.insulation = insulation;
            this.warmUp = warmUp;
            this.tag = TagKey.create(Registries.BLOCK, HarshWinter.id("insulation/" + key));
        }

        public static Material of(BlockState state) {
            for (Material m : values()) {
                if (m != OTHER && state.is(m.tag)) return m;
            }
            return OTHER;
        }
    }

    /** Блоки, которые не полные, но всё равно закрывают проём (двери, люки, панели, ступени). */
    private static final TagKey<Block> PASSABLE_WALLS = TagKey.create(Registries.BLOCK, HarshWinter.id("shelter_walls"));

    /**
     * @param quality   0..1 — насколько укрытие держит тепло (0 — открытая местность)
     * @param enclosure 0..1 — доля направлений, закрытых стенами/крышей
     * @param material  основной материал стен
     */
    public record Result(float quality, float enclosure, Material material) {
        public static final Result NONE = new Result(0.0F, 0.0F, Material.OTHER);
    }

    private static final int RAY_LENGTH = 10;
    // Горизонтальные направления (8 шт.) — пускаются на уровне ног и головы
    private static final int[][] HORIZONTAL = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };
    // Вверх и вверх-вбок
    private static final int[][] UPWARD = {
            {0, 1, 0}, {1, 1, 0}, {-1, 1, 0}, {0, 1, 1}, {0, 1, -1}
    };

    public static Result evaluate(Level level, Player player) {
        BlockPos feet = player.blockPosition();
        BlockPos head = feet.above();

        int rays = 0, hits = 0;
        float insulationSum = 0.0F;
        int[] counts = new int[Material.values().length];

        for (int[] d : HORIZONTAL) {
            for (BlockPos start : new BlockPos[]{feet, head}) {
                rays++;
                BlockState hit = cast(level, start, d[0], 0, d[1]);
                if (hit != null) {
                    Material m = Material.of(hit);
                    hits++;
                    insulationSum += m.insulation;
                    counts[m.ordinal()]++;
                }
            }
        }
        boolean roof = false;
        for (int[] d : UPWARD) {
            // крыша важнее стен — считаем её с двойным весом
            rays += 2;
            BlockState hit = cast(level, head, d[0], d[1], d[2]);
            if (hit != null) {
                Material m = Material.of(hit);
                hits += 2;
                insulationSum += m.insulation * 2;
                counts[m.ordinal()] += 2;
                if (d[0] == 0 && d[2] == 0) roof = true;
            }
        }
        if (hits == 0) return Result.NONE;

        float enclosure = (float) hits / rays;
        float insulation = insulationSum / hits;

        Material main = Material.OTHER;
        int best = -1;
        for (Material m : Material.values()) {
            if (counts[m.ordinal()] > best) {
                best = counts[m.ordinal()];
                main = m;
            }
        }

        // Плавно: меньше 50 % закрыто — это не укрытие, 100 % — полноценное.
        float closed = Mth.clamp((enclosure - 0.5F) / 0.5F, 0.0F, 1.0F);
        closed = closed * closed * (3 - 2 * closed);
        float quality = insulation * closed;
        if (!roof) quality *= 0.3F;
        return new Result(quality, enclosure, main);
    }

    /** Луч по блокам; возвращает первый «стеновой» блок или null. */
    private static BlockState cast(Level level, BlockPos start, int dx, int dy, int dz) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 1; i <= RAY_LENGTH; i++) {
            p.set(start.getX() + dx * i, start.getY() + dy * i, start.getZ() + dz * i);
            BlockState state = level.getBlockState(p);
            if (state.isAir()) continue;
            if (isWall(level, p, state)) return state;
        }
        return null;
    }

    public static boolean isWall(Level level, BlockPos pos, BlockState state) {
        // Открытая дверь, люк или калитка — это дыра, через которую уходит тепло
        if (isOpenDoor(state)) return false;
        if (state.is(PASSABLE_WALLS)) return true;
        if (state.is(BlockTags.LEAVES)) return true;
        return state.isCollisionShapeFullBlock(level, pos);
    }

    public static boolean isOpenDoor(BlockState state) {
        return state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)
                && state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN);
    }

    private Shelter() {}
}
