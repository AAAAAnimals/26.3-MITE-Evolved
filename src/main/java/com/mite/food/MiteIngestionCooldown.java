package com.mite.food;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Transient server counterpart of bdc:356-362's 1000 ms ingestion wait. */
public final class MiteIngestionCooldown {
    private static final Map<UUID, Long> DEADLINES = new HashMap<>();

    private MiteIngestionCooldown() { }

    public static synchronized boolean enabled(UUID player, long now) {
        Long deadline = DEADLINES.get(player);
        if (deadline == null) return true;
        if (now < deadline) return false;
        DEADLINES.remove(player);
        return true;
    }

    public static synchronized void completed(UUID player, long now) {
        // Discard expired players even if they never try to eat again (disconnect/death).
        DEADLINES.values().removeIf(deadline -> deadline <= now);
        DEADLINES.put(player, now + 1000L);
    }
}
