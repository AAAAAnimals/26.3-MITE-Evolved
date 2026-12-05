package com.mite.world.map;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * 每维度世界地图的登记与转发（{@code js.java:169-175} / {@code :1516-1525}）。
 *
 * <p>canonical：
 * <pre>
 * if (this.t.i == 0 &amp;&amp; this.a.isServerSideMappingEnabled() &amp;&amp; this.world_map == null)   // js.java:169
 *    this.world_map = new WorldMap(this);                                              // js.java:170
 * if (this.world_map != null)                                                         // js.java:173
 *    this.world_map.writeToFileProgressively(false);                                  // js.java:174
 * ...
 * public void markWorldMapPixelDirty(int x, int z) { if (world_map != null) world_map.markPixelDirty(x, z); }  // js.java:1516-1521
 * public int addWorldMapSurvey(...) { return world_map != null ? world_map.addSurvey(this, ...) : 0; }         // js.java:1523-1525
 * </pre>
 *
 * <p>R196 的 {@code world_map} 只在主世界非 null，因此对其它维度 {@code addSurvey}/{@code markPixelDirty}
 * 一律是空操作 —— 端口保持同一语义。
 */
public final class MiteWorldMapHolder {
    private static final Map<ResourceKey<Level>, MiteWorldMap> MAPS = new ConcurrentHashMap<>();

    private MiteWorldMapHolder() {
    }

    /** {@code js.java:169-175}：主世界 + 映射开启时创建，之后每 tick 推进渐进写。 */
    public static MiteWorldMap tick(final ServerLevel level) {
        if (!Level.OVERWORLD.equals(level.dimension()) || !MiteMappingConfig.serverSideMappingEnabled()) {
            return null;
        }
        MiteMappingConfig.logOnce();
        final MiteWorldMap map = MAPS.computeIfAbsent(level.dimension(), key -> new MiteWorldMap(level));
        map.writeToFileProgressively(false);
        return map;
    }

    /** {@code js.java:1516-1521}（{@code adw.java:957} 方块变更成功后调用）。 */
    public static void markPixelDirty(final ServerLevel level, final int x, final int z) {
        final MiteWorldMap map = MAPS.get(level.dimension());
        if (map != null) {
            map.markPixelDirty(x, z);
        }
    }

    /** {@code js.java:1523-1525}：没有地图时返回 0（R196 语义，调用方据此决定"测完"）。 */
    public static int survey(final ServerLevel level, final int centerX, final int centerZ,
            final int radius, final boolean doneByMap) {
        final MiteWorldMap map = MAPS.get(level.dimension());
        return map == null ? 0 : map.addSurvey(level, centerX, centerZ, radius, doneByMap);
    }

    /** 世界创建时清掉旧文件（{@code js.java:1276} {@code WorldMap.deleteMapFile(this)}）。 */
    public static void deleteMapFile(final ServerLevel level) {
        MAPS.remove(level.dimension());
        MiteWorldMap.deleteMapFile(level);
    }
}
