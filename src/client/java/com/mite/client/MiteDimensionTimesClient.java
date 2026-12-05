package com.mite.client;

import com.mite.content.MiteDimensionLevelData;
import com.mite.content.MiteDimensionTimesData;
import com.mite.content.MiteDimensionTimesPayload;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;

/** bcw:733-740 + bdd:25-41: one four-age array per connection, only the current dimension locally ticks. */
public final class MiteDimensionTimesClient {
    private static final long[] TIMES = new long[4];
    private static ClientPacketListener connection;
    private MiteDimensionTimesClient() { }

    public static void beginConnection(ClientPacketListener handler) {
        if (connection == handler) return;
        reset();
        connection = handler;
    }
    public static void reset() {
        connection = null;
        java.util.Arrays.fill(TIMES, 0L);
    }
    public static void levelCreated(ClientLevel level, ClientPacketListener handler) {
        beginConnection(handler);
        int index = MiteDimensionTimesData.index(level.dimension());
        if (index >= 0) level.setTimeFromServer(TIMES[index]);
    }
    public static void receive(MiteDimensionTimesPayload payload, ClientLevel level, ClientPacketListener handler) {
        if (handler == null) return;
        beginConnection(handler);
        long[] received = payload.times();
        System.arraycopy(received, 0, TIMES, 0, TIMES.length);
        if (level != null) {
            int index = MiteDimensionTimesData.index(level.dimension());
            if (index >= 0) level.setTimeFromServer(TIMES[index]);
        }
    }
    /** Suppress just the unrelated host primary-age argument; leave all its ServerClockManager data intact. */
    public static long vanillaTime(ClientPacketListener handler, ClientLevel level, long hostTime) {
        if (level == null) return hostTime;
        int index = MiteDimensionTimesData.index(level.dimension());
        if (index < 0) return hostTime;
        beginConnection(handler);
        return TIMES[index];
    }
    public static void afterLocalTick(ClientLevel level) {
        int index = MiteDimensionTimesData.index(level.dimension());
        if (index < 0) return;
        TIMES[index] = level.getGameTime();
        MiteDimensionLevelData.refreshTimeDependentCaches(level);
    }
    public static void afterTimeSet(ClientLevel level) {
        int index = MiteDimensionTimesData.index(level.dimension());
        if (index >= 0) MiteDimensionLevelData.refreshTimeDependentCaches(level);
    }
}
