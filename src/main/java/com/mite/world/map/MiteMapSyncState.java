package com.mite.world.map;

/**
 * R196 {@code alj}（{@code alj.java:1-85}）里与**发包**相关的状态，按"地图 × 持有者"一份。
 *
 * <p>字段逐项对应（{@code alj.java} 原名 → 本类）：
 * <ul>
 *   <li>{@code int[] b}（{@code :3}，128 列"最小待发行"，初值 0）→ {@link #columnMin}</li>
 *   <li>{@code int[] c}（{@code :4}，128 列"最大待发行"，初值 127）→ {@link #columnMax}</li>
 *   <li>{@code int f}（{@code :5}，列游标）→ {@link #columnCursor}</li>
 *   <li>{@code int g}（{@code :6}，图标包节流计数，初值 0）→ {@link #iconCounter}</li>
 *   <li>{@code byte[] h}（{@code :7}，上次图标包字节，用于逐字节去重）→ {@link #lastIconPacket}</li>
 *   <li>{@code boolean i}（{@code :9}，首包标志）→ {@link #scaleSent}</li>
 * </ul>
 * {@code alj.d}（渲染步进）由现代 {@code HoldingPlayer.step} 承担；
 * {@code alj.world_map_survey_finished} 由 {@link MiteMapSurveyState} 承担。
 */
public final class MiteMapSyncState {
    /** {@code alj.java:15-22}：{@code b[i]=0}、{@code c[i]=127}。 */
    public final int[] columnMin = new int[128];
    public final int[] columnMax = new int[128];
    /** {@code alj.java:5}。 */
    public int columnCursor;
    /** {@code alj.java:6}：初值 0，首次 {@code --g < 0} 出图标包。 */
    public int iconCounter;
    /** {@code alj.java:7}。 */
    public byte[] lastIconPacket;
    /** {@code alj.java:9}：false ⇒ 下一次调用返回 {@code {2, scale}} 首包。 */
    public boolean scaleSent;

    public MiteMapSyncState() {
        for (int i = 0; i < this.columnMin.length; i++) {
            this.columnMin[i] = 0;
            this.columnMax[i] = 127;
        }
    }
}
