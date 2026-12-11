package net.harshwinter.entity;

import net.minecraft.world.entity.animal.Wolf;

/** Отметка «запряжён» хранится в постоянных данных волка. */
public final class DogHarness {
    private static final String KEY = "harshwinter_harness";

    public static boolean isHarnessed(Wolf wolf) {
        return wolf.getPersistentData().getBoolean(KEY);
    }

    public static void setHarnessed(Wolf wolf, boolean value) {
        if (value) wolf.getPersistentData().putBoolean(KEY, true);
        else wolf.getPersistentData().remove(KEY);
    }

    private DogHarness() {}
}
