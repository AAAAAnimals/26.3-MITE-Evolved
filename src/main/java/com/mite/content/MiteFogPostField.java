package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Maintains the deterministic R196 fog-post field while the 131x131 window slides. */
public final class MiteFogPostField {
    private static final int RADIUS = 65;
    private static final int MAX_OVERLAP_SHIFT = RADIUS * 2;

    private final ArrayList<long[]> posts = new ArrayList<>();
    private Random random;
    private long hashedType;
    private boolean initialized;
    private int centerX;
    private int centerZ;
    public List<long[]> update(int nextCenterX, int nextCenterZ, long nextHashedSeed) {
        long dx = (long) nextCenterX - centerX;
        long dz = (long) nextCenterZ - centerZ;
        boolean full = !initialized || Math.abs(dx) > MAX_OVERLAP_SHIFT || Math.abs(dz) > MAX_OVERLAP_SHIFT;

        if (full || dx != 0 || dz != 0) {
            random = new Random();
            random.setSeed(0L);
            random.nextInt();
            hashedType = random.nextLong();
        }

        if (full) {
            posts.clear();
            for (int x = nextCenterX - RADIUS; x <= nextCenterX + RADIUS; x++) {
                for (int z = nextCenterZ - RADIUS; z <= nextCenterZ + RADIUS; z++) {
                    addIfPost(x, z, nextHashedSeed);
                }
            }
        } else if (dx != 0 || dz != 0) {
            slide(nextCenterX, nextCenterZ, nextHashedSeed);
        }

        centerX = nextCenterX;
        centerZ = nextCenterZ;
        initialized = true;
        return posts;
    }

    public void invalidate() {
        initialized = false;
        posts.clear();
    }

    public float proximity(double viewerX, double viewerZ) {
        float nearest = 1024.0F;
        for (long[] post : posts) {
            double dx = viewerX - post[0] * 16;
            double dz = viewerZ - post[1] * 16;
            float distance = (float) Math.sqrt(dx * dx + dz * dz);
            if (distance < nearest) nearest = distance;
        }
        return nearest >= 1024.0F ? 0.0F : 1.0F - nearest / 1024.0F;
    }

    private void slide(int nextCenterX, int nextCenterZ, long nextHashedSeed) {
        int oldMinX = centerX - RADIUS;
        int oldMaxX = centerX + RADIUS;
        int oldMinZ = centerZ - RADIUS;
        int oldMaxZ = centerZ + RADIUS;
        int newMinX = nextCenterX - RADIUS;
        int newMaxX = nextCenterX + RADIUS;
        int newMinZ = nextCenterZ - RADIUS;
        int newMaxZ = nextCenterZ + RADIUS;

        for (int i = posts.size() - 1; i >= 0; i--) {
            long[] post = posts.get(i);
            if (post[0] < newMinX || post[0] > newMaxX || post[1] < newMinZ || post[1] > newMaxZ) {
                posts.remove(i);
            }
        }

        if (newMinX < oldMinX) addRectangle(newMinX, oldMinX - 1, newMinZ, newMaxZ, nextHashedSeed);
        if (newMaxX > oldMaxX) addRectangle(oldMaxX + 1, newMaxX, newMinZ, newMaxZ, nextHashedSeed);
        int overlapMinX = Math.max(newMinX, oldMinX);
        int overlapMaxX = Math.min(newMaxX, oldMaxX);
        if (newMinZ < oldMinZ) addRectangle(overlapMinX, overlapMaxX, newMinZ, oldMinZ - 1, nextHashedSeed);
        if (newMaxZ > oldMaxZ) addRectangle(overlapMinX, overlapMaxX, oldMaxZ + 1, newMaxZ, nextHashedSeed);
    }

    private void addRectangle(int minX, int maxX, int minZ, int maxZ, long nextHashedSeed) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) addIfPost(x, z, nextHashedSeed);
        }
    }

    private void addIfPost(int chunkX, int chunkZ, long nextHashedSeed) {
        int hash = (17 * 31 + chunkX) * 31 + chunkZ;
        random.setSeed(hash * hashedType * nextHashedSeed);
        random.nextInt();
        if (random.nextInt(4828) == 0) posts.add(new long[] {chunkX, chunkZ});
    }
}
