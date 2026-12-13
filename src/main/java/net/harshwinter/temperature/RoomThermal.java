package net.harshwinter.temperature;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Тепловая инерция дома. Печь не нагревает комнату мгновенно: тепло копится в стенах.
 * Деревянный дом прогревается быстро, но быстро и остывает; каменный и кирпичный — греется долго,
 * зато держит тепло, когда печь погасла. Запоминается накопленное тепло каждой комнаты.
 */
public final class RoomThermal {
    /** Через сколько тиков без посещения комната забывается (она к тому времени давно остыла). */
    private static final long FORGET = 24000L * 3;

    private record Entry(float heat, long tick) {}

    public static class Data extends SavedData {
        public static final String NAME = "harshwinter_room_heat";
        final Long2ObjectOpenHashMap<Entry> rooms = new Long2ObjectOpenHashMap<>();

        static Factory<Data> factory() {
            return new Factory<>(Data::new, Data::load, null);
        }

        static Data load(CompoundTag tag, HolderLookup.Provider r) {
            Data d = new Data();
            ListTag list = tag.getList("Rooms", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag c = list.getCompound(i);
                d.rooms.put(c.getLong("Pos"), new Entry(c.getFloat("Heat"), c.getLong("Tick")));
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider r) {
            ListTag list = new ListTag();
            for (Long2ObjectMap.Entry<Entry> e : rooms.long2ObjectEntrySet()) {
                CompoundTag c = new CompoundTag();
                c.putLong("Pos", e.getLongKey());
                c.putFloat("Heat", e.getValue().heat());
                c.putLong("Tick", e.getValue().tick());
                list.add(c);
            }
            tag.put("Rooms", list);
            return tag;
        }
    }

    private static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Data.factory(), Data.NAME);
    }

    /** Чистая формула: к чему придёт тепло комнаты за dt секунд. */
    public static float approach(float current, float target, float seconds, Room.Result room) {
        float tau = target > current ? room.warmUp() : room.coolDown();
        return target + (current - target) * (float) Math.exp(-seconds / Math.max(1.0F, tau));
    }

    /** Текущее (накопленное) тепло комнаты, °C. Обновляет запись. */
    public static float current(Level level, Room.Result room) {
        float target = room.heating();
        if (!room.enclosed() || !(level instanceof ServerLevel server)) return target;
        Data d = data(server);
        long now = level.getGameTime();
        Entry e = d.rooms.get(room.anchor());
        float heat = e == null ? 0.0F : approach(e.heat(), target, Math.max(0, now - e.tick()) / 20.0F, room);
        if (e == null || e.tick() != now) {
            d.rooms.put(room.anchor(), new Entry(heat, now));
            if (d.rooms.size() > 512) d.rooms.long2ObjectEntrySet().removeIf(x -> now - x.getValue().tick() > FORGET);
            d.setDirty();
        }
        return heat;
    }

    private RoomThermal() {}
}
