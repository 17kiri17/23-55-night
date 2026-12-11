package net.harshwinter.blizzard;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

/** Состояние бури, сохраняется вместе с миром (data/harshwinter_blizzard.dat). */
public class BlizzardData extends SavedData {
    public static final String NAME = "harshwinter_blizzard";

    /** Сколько тиков осталось до начала следующей бури (если бури нет). */
    public int cooldown = -1;
    /** Сколько тиков осталось у текущей бури (0 — бури нет). */
    public int remaining;
    /** Полная длительность текущей бури — для плавного нарастания и стихания. */
    public int duration;
    /** Сила текущей бури (Severity.ordinal). */
    public int severity;
    /** Было ли уже предупреждение о приближении бури. */
    public boolean warned;

    public static SavedData.Factory<BlizzardData> factory() {
        return new SavedData.Factory<>(BlizzardData::new, BlizzardData::load, null);
    }

    public Severity severity() {
        return Severity.byId(severity);
    }

    public static BlizzardData load(CompoundTag tag, HolderLookup.Provider registries) {
        BlizzardData d = new BlizzardData();
        d.cooldown = tag.contains("Cooldown") ? tag.getInt("Cooldown") : -1;
        d.remaining = tag.getInt("Remaining");
        d.duration = tag.getInt("Duration");
        d.severity = tag.getInt("Severity");
        d.warned = tag.getBoolean("Warned");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Cooldown", cooldown);
        tag.putInt("Remaining", remaining);
        tag.putInt("Duration", duration);
        tag.putInt("Severity", severity);
        tag.putBoolean("Warned", warned);
        return tag;
    }
}
