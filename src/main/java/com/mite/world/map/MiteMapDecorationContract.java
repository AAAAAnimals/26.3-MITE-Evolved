package com.mite.world.map;

/** Canonical ali:99-112 and als:72-73; no host registry or world dependencies. */
public final class MiteMapDecorationContract {
    private MiteMapDecorationContract() {}

    public static boolean inside(float xDelta, float zDelta) {
        return xDelta >= -63.0F && zDelta >= -63.0F && xDelta <= 63.0F && zDelta <= 63.0F;
    }

    public static byte coordinate(float delta) {
        return (byte) (delta * 2.0F + 0.5);
    }

    public static byte negativeDimensionRotation(long dimensionTotalTime) {
        int timeOfDay = (int) (dimensionTotalTime % 24000L);
        int s = timeOfDay / 10;
        return (byte) ((s * s * 34187121 + s * 121 >> 15) & 15);
    }
}
