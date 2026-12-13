package net.harshwinter.survival;

import net.harshwinter.HarshWinter;
import net.harshwinter.registry.ModDataComponents;
import net.harshwinter.registry.ModItems;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Порча еды. У скоропортящейся еды есть срок годности (хранится в предмете).
 * Сырое мясо и рыба — 2 дня, готовая еда — 4, овощи и фрукты — 8. Вяленое мясо, варенье и т.п. не портятся.
 * Холод сохраняет еду: в сундуке на морозе (ниже 0 °C) или рядом со льдом/снегом (ледник) срок стоит на месте,
 * в прохладе (ниже 6 °C) идёт вдвое медленнее. В инвентаре на морозе — тоже.
 * Испортившееся мясо становится гнилой плотью, остальное — гнилью.
 */
public final class Spoilage {
    private static TagKey<Item> tag(String n) {
        return TagKey.create(Registries.ITEM, HarshWinter.id(n));
    }

    public static final TagKey<Item> FAST = tag("perishable/fast");
    public static final TagKey<Item> MEDIUM = tag("perishable/medium");
    public static final TagKey<Item> SLOW = tag("perishable/slow");
    public static final TagKey<Item> ROTS_TO_FLESH = tag("rots_to_flesh");

    private static final long DAY = 24000L;
    private static final long ROUND = 1200L;
    private static final String LAST_CHECK = "harshwinter_spoil_check";

    /** Срок годности в тиках или -1, если не портится. */
    public static long shelfLife(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        if (stack.is(FAST)) return 2 * DAY;
        if (stack.is(MEDIUM)) return 4 * DAY;
        if (stack.is(SLOW)) return 8 * DAY;
        return -1;
    }

    private static long roundUp(long t) {
        return (t + ROUND - 1) / ROUND * ROUND;
    }

    /** Проставить срок годности, если его ещё нет. */
    public static void stamp(ItemStack stack, long now) {
        long life = shelfLife(stack);
        if (life > 0 && !stack.has(ModDataComponents.EXPIRY.get())) {
            stack.set(ModDataComponents.EXPIRY.get(), roundUp(now + life));
        }
    }

    /** Отодвинуть срок (холод). */
    private static void delay(ItemStack stack, long ticks) {
        Long e = stack.get(ModDataComponents.EXPIRY.get());
        if (e != null && ticks > 0) stack.set(ModDataComponents.EXPIRY.get(), e + ticks);
    }

    /** Если еда испортилась — вернуть, чем она стала, иначе null. */
    private static ItemStack rotIfExpired(ItemStack stack, long now) {
        Long e = stack.get(ModDataComponents.EXPIRY.get());
        if (e == null || now < e) return null;
        Item to = stack.is(ROTS_TO_FLESH) ? Items.ROTTEN_FLESH : ModItems.SPOILED_FOOD.get();
        return new ItemStack(to, stack.getCount());
    }

    /** Коэффициент сохранности: 1 — срок стоит на месте, 0.5 — идёт вдвое медленнее, 0 — обычно. */
    private static float coldFactor(float temperature) {
        if (temperature < 0.0F) return 1.0F;
        if (temperature < 6.0F) return 0.5F;
        return 0.0F;
    }

    /** Инвентарь игрока, раз в 20 секунд. */
    public static void tickPlayer(ServerPlayer p, float ambient, long elapsed) {
        long now = p.level().getGameTime();
        float factor = coldFactor(ambient);
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (shelfLife(s) <= 0) continue;
            stamp(s, now);
            delay(s, (long) (elapsed * factor));
            ItemStack rotten = rotIfExpired(s, now);
            if (rotten != null) inv.setItem(i, rotten);
        }
    }

    /**
     * Температура хранения: ящик со льдом — −10, подвал-ледник (под землёй и лёд/снег в 3 блоках) — −5,
     * просто подвал — около +4 (еда портится вдвое медленнее), иначе — температура воздуха.
     */
    public static float storageTemperature(Level level, BlockPos pos) {
        if (iceBox(level, pos)) return -10.0F;
        float under = TemperatureLogic.undergroundFactor(TemperatureLogic.naturalCover(level, pos));
        if (under >= 0.5F && iceNearby(level, pos, 3)) return -5.0F;
        return TemperatureLogic.ambient(level, pos, 0.6F);
    }

    public static boolean iceNearby(Level level, BlockPos pos, int r) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -r, -r), pos.offset(r, r, r))) {
            BlockState s = level.getBlockState(p);
            if (s.is(BlockTags.ICE) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) return true;
        }
        return false;
    }

    /** Ледник: рядом лёд или снег. */
    private static boolean iceBox(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockState s = level.getBlockState(pos.relative(d));
            if (s.is(BlockTags.ICE) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) return true;
            if (s.getBlock() instanceof net.harshwinter.block.CoolerBlock && s.getValue(net.harshwinter.block.CoolerBlock.LIT)) return true;
        }
        return false;
    }

    /** Открыли контейнер: досчитать порчу за время, пока он стоял закрытым. */
    public static void processContainer(ServerLevel level, BlockPos pos, BlockEntity be) {
        if (!(be instanceof Container c)) return;
        long now = level.getGameTime();
        CompoundTag data = be.getPersistentData();
        long last = data.contains(LAST_CHECK) ? data.getLong(LAST_CHECK) : now;
        long elapsed = Math.max(0, now - last);
        float temp = storageTemperature(level, pos);
        float factor = coldFactor(temp);
        boolean changed = false;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (shelfLife(s) <= 0) continue;
            if (!s.has(ModDataComponents.EXPIRY.get())) stamp(s, last);
            delay(s, (long) (elapsed * factor) / ROUND * ROUND);
            ItemStack rotten = rotIfExpired(s, now);
            if (rotten != null) c.setItem(i, rotten);
            changed = true;
        }
        data.putLong(LAST_CHECK, now);
        if (changed) be.setChanged();
    }

    private Spoilage() {}
}
