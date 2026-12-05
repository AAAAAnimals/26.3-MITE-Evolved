package com.mite.world.map;

import com.mite.mixin.R196MapItemSavedDataCtor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * R196 地图数据工厂（{@code yh.java:21-38} {@code a(ye,abw)} 的移植）。
 *
 * <p>canonical：
 * <pre>
 * var4.d = 3;                                                    // yh.java:28 —— 固定 scale 3
 * int var5 = 128 * (1 &lt;&lt; var4.d);                               // yh.java:29
 * var4.a = Math.round((float)par2World.N().c() / var5) * var5;   // yh.java:30 —— float 除法
 * var4.b = Math.round(par2World.N().e() / var5) * var5;          // yh.java:31 —— **整型除法**（MITE 的不对称）
 * var4.c = (byte)par2World.t.i;                                  // yh.java:32 —— 维度
 * </pre>
 *
 * <p>三点与现代 {@code MapItemSavedData.createFresh}（{@code MapItemSavedData.java:130-144}）不同，必须接管：
 * <ol>
 *   <li>scale 恒为 3（现代由调用方给，空地图给 0）；</li>
 *   <li>中心取**世界出生点**（{@code WorldInfo.spawnX/spawnZ}，即现代
 *       {@code level.getLevelData().getRespawnData().pos()}），不是玩家坐标；</li>
 *   <li>取整是 {@code round(x/size)*size}，现代是 {@code floor((x+64)/size)*size + size/2 - 64}（差 64 偏移）。</li>
 * </ol>
 *
 * <p>中心/scale 在 {@link MapItemSavedData} 里是 {@code final} 字段，因此只能经由构造器
 * {@link R196MapItemSavedDataCtor} 建实例（现代 {@code createFresh} 无法表达 R196 的中心）。
 */
public final class MiteMapFactory {
    /** R196 {@code ali.d} 的初值（{@code yh.java:28}）。 */
    public static final byte INITIAL_SCALE = 3;

    private MiteMapFactory() {
    }

    /** 复刻 {@code yh.java:28-34}：以世界出生点为中心、scale 3 的新地图数据。 */
    public static MapItemSavedData create(final Level level, final boolean trackingPosition,
            final boolean unlimitedTracking) {
        final BlockPos spawn = level.getLevelData().getRespawnData().pos();
        return create(spawn.getX(), spawn.getZ(), trackingPosition, unlimitedTracking, level.dimension());
    }

    /** {@code yh.java:28-34}（显式坐标版本，供测试/复刻用）。 */
    public static MapItemSavedData create(final int spawnX, final int spawnZ,
            final boolean trackingPosition, final boolean unlimitedTracking,
            final net.minecraft.resources.ResourceKey<Level> dimension) {
        final byte scale = INITIAL_SCALE;                     // yh.java:28
        final int size = 128 * (1 << scale);                  // yh.java:29
        final int centerX = Math.round((float) spawnX / size) * size;   // yh.java:30（float 除法）
        final int centerZ = Math.round((float) (spawnZ / size)) * size; // yh.java:31（整型除法）
        return R196MapItemSavedDataCtor.mite$new(
                centerX, centerZ, scale, trackingPosition, unlimitedTracking, false, dimension);
    }

    /** R196 {@code yh.java:222-240} {@code d(ye,abw,uf)}：扩图 = 复制中心 + scale+1（夹 4），**不重新取整**。 */
    public static MapItemSavedData scaled(final MapItemSavedData original) {
        byte scale = (byte) (original.scale + 1);             // yh.java:228
        if (scale > 4) {                                      // yh.java:229-231
            scale = 4;
        }
        return R196MapItemSavedDataCtor.mite$new(
                original.centerX, original.centerZ, scale,             // yh.java:233-235
                true, false, false, original.dimension);
    }
}
