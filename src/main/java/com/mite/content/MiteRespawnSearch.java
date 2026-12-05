package com.mite.content;

/**
 * R196 uf.a -> anb.getNearestEmptyChunkCoordinates (anb:167-237).
 *
 * <p>This is deliberately an API-neutral adapter.  The modern respawn
 * dispatcher can supply the world collision/raycast implementation without
 * replacing the canonical candidate order or silently using the modern bed
 * dismount algorithm.</p>
 */
public final class MiteRespawnSearch {
    // anb.a:2-3; preserve the canonical direction table (the foot is head-a[direction]).
    private static final int[][] BED_OFFSET = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
    private static final int[] DY = {0, -1, 1};

    public interface World {
        void ensureChunk(int chunkX, int chunkZ);
        boolean solid(int x, int y, int z);
        boolean passable(int x, int y, int z, boolean allowLiquid);
        boolean specialPassable(int x, int y, int z);
        boolean nonSolid(int x, int y, int z);
        boolean canSee(int fromX, int fromY, int fromZ, int toX, int toY, int toZ);
    }

    public record Position(int x, int y, int z) { }

    /**
     * canonical {@code anb.getNearestEmptyChunkCoordinates} 的 {@code prescribed_pos}（{@code anb:167} 第 6 参）。
     * R196 传的是 {@code uf.getVec3(pos_x_before_bed, pos_y_before_bed, pos_z_before_bed)}，三个分量都是
     * {@code double}，且 {@code anb:193} 用 {@code floor(prescribed.d + 0.95)} 判定 —— 因此必须保留小数位，
     * 不能先取整再传入（见 {@link #find(World,int,int,int,int,int,Prescribed)}）。
     */
    public record Prescribed(double x, double y, double z) { }

    /** direction is R196 bed metadata & 3; prescribed is null for respawn. */
    public static Position find(World world, int headX, int headY, int headZ,
                                int directionMetadata, int par4, Position prescribed) {
        return find(world, headX, headY, headZ, directionMetadata, par4,
                prescribed == null ? null : new Prescribed(prescribed.x(), prescribed.y(), prescribed.z()));
    }

    /** 同上，但按 canonical 口径接收精确的 prescribed 坐标（{@code anb:193}）。 */
    public static Position find(World world, int headX, int headY, int headZ,
                                int directionMetadata, int par4, Prescribed prescribed) {
        world.ensureChunk(headX - 3 >> 4, headZ - 3 >> 4);
        world.ensureChunk(headX + 3 >> 4, headZ - 3 >> 4);
        world.ensureChunk(headX - 3 >> 4, headZ + 3 >> 4);
        world.ensureChunk(headX + 3 >> 4, headZ + 3 >> 4);
        int direction = directionMetadata & 3;
        int footX = headX - BED_OFFSET[direction][0];
        int footZ = headZ - BED_OFFSET[direction][1];
        for (int outer = prescribed == null ? 1 : 0; outer < 2; outer++) {
            for (int yIndex = 0; yIndex < DY.length; yIndex++) {
                for (int part = 0; part <= 1; part++) {
                    int minX = headX - BED_OFFSET[direction][0] * part - 1;
                    int minZ = headZ - BED_OFFSET[direction][1] * part - 1;
                    int maxX = minX + 2, maxZ = minZ + 2;
                    if (outer == 0) { minX -= 2; minZ -= 2; maxX += 2; maxZ += 2; }
                    for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
                        int y = headY + DY[yIndex];
                        if (outer == 0 && (x != floor(prescribed.x()) || y != floor(prescribed.y() + .95) || z != floor(prescribed.z()))) continue;
                        if (!world.solid(x, y - 1, z)) continue;
                        if (!free(world, x, y, z) || !free(world, x, y + 1, z)) continue;
                        if (par4 <= 0) {
                            if (world.canSee(x, y + 1, z, headX, headY, headZ)
                                    || world.canSee(x, y, z, headX, headY, headZ)
                                    || world.canSee(x, y + 1, z, footX, headY, footZ)
                                    || world.canSee(x, y, z, footX, headY, footZ)) return new Position(x, y, z);
                        }
                        par4--;
                    }
                }
            }
        }
        if (world.nonSolid(headX, headY + 1, headZ) && world.nonSolid(headX, headY + 2, headZ) && par4 <= 0)
            return new Position(headX, headY + 1, headZ);
        if (world.nonSolid(footX, headY + 1, footZ) && world.nonSolid(footX, headY + 2, footZ) && par4 <= 0)
            return new Position(footX, headY + 1, footZ);
        return null;
    }

    private static boolean free(World world, int x, int y, int z) {
        return world.passable(x, y, z, true) || world.specialPassable(x, y, z);
    }

    private static int floor(double value) { return (int)Math.floor(value); }
    private MiteRespawnSearch() { }
}
