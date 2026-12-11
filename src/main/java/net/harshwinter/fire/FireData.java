package net.harshwinter.fire;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

/** Топливо костров и остаток горения факелов, поставленных игроками. Отдельно для каждого измерения. */
public class FireData extends SavedData {
    public static final String NAME = "harshwinter_fire";

    /** Позиция костра → оставшееся топливо в тиках. */
    public final Long2IntOpenHashMap campfires = new Long2IntOpenHashMap();
    /** Позиция факела → сколько ещё гореть в тиках. */
    public final Long2IntOpenHashMap torches = new Long2IntOpenHashMap();

    public static SavedData.Factory<FireData> factory() {
        return new SavedData.Factory<>(FireData::new, FireData::load, null);
    }

    public static FireData load(CompoundTag tag, HolderLookup.Provider registries) {
        FireData d = new FireData();
        read(tag.getLongArray("CampfirePos"), tag.getIntArray("CampfireFuel"), d.campfires);
        read(tag.getLongArray("TorchPos"), tag.getIntArray("TorchTime"), d.torches);
        return d;
    }

    private static void read(long[] pos, int[] val, Long2IntOpenHashMap into) {
        for (int i = 0; i < Math.min(pos.length, val.length); i++) into.put(pos[i], val[i]);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("CampfirePos", campfires.keySet().toLongArray());
        tag.putIntArray("CampfireFuel", valuesInKeyOrder(campfires));
        tag.putLongArray("TorchPos", torches.keySet().toLongArray());
        tag.putIntArray("TorchTime", valuesInKeyOrder(torches));
        return tag;
    }

    private static int[] valuesInKeyOrder(Long2IntOpenHashMap map) {
        long[] keys = map.keySet().toLongArray();
        int[] out = new int[keys.length];
        for (int i = 0; i < keys.length; i++) out[i] = map.get(keys[i]);
        return out;
    }
}
