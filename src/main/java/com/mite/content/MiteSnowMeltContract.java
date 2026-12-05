package com.mite.content;

/** yc:1659-1661 and ye:1140-1153; no clamping or early exit changes. */
public final class MiteSnowMeltContract {
    private MiteSnowMeltContract() {}

    @FunctionalInterface
    public interface FloatDraw { float nextFloat(); }

    public static float chance(float temperature) {
        return (temperature - 1.0F) * 1.0E-4F;
    }

    public static int disappeared(int count, float chance, FloatDraw random) {
        int disappeared = 0;
        if (chance > 0.0F) {
            for (int i = 0; i < count; i++) {
                if (random.nextFloat() < chance) disappeared++;
            }
        }
        return disappeared;
    }
}
