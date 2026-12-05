package com.mite.world.map;

import net.minecraft.world.entity.player.Player;

/**
 * R196 逐列补丁同步的端口接口（{@code ali.java:146-159} + {@code alj.java:63-81}）。
 *
 * <p>R196 的地图数据不整块下发，而是**每 tick 一列**：渲染器写完整一列后调
 * {@code ali.a(int col, int minRow, int maxRow)}（{@code ali.java:146-159}），它对该地图的
 * **每个** {@code alj} 持有者执行：
 * <pre>
 * super.c();                                            // setDirty()
 * if (var5.b[col] &lt; 0 || var5.b[col] &gt; minRow) var5.b[col] = minRow;
 * if (var5.c[col] &lt; 0 || var5.c[col] &lt; maxRow) var5.c[col] = maxRow;
 * </pre>
 * 之后 {@code alj.a(ye)}（{@code alj.java:63-81}）按 {@code col = f++ * 11 % 128} 游标取列，
 * 若 {@code b[col] >= 0} 就发出 {@code {0, col, startY, colors...}} 并把 {@code b/c} 置 -1。
 *
 * <p>现代 {@code MapItemSavedData.HoldingPlayer}（{@code MapItemSavedData.java:485-560}）
 * 用"脏矩形"代替逐列游标（{@code markColorsDirty}/{@code createPatch}/{@code nextUpdatePacket}），
 * 字节级语义不同。端口在 {@code com.mite.mixin.R196MapItemSavedDataMixin} 里以本接口承载
 * R196 的 {@code b/c/f} 状态，并在 {@code getUpdatePacket} 处接管发包。
 */
public interface MiteMapPacketSync {
    /**
     * {@code ali.java:146-159}：把某列的脏行区间并入该玩家的待发状态（-1 表示"该列无待发"）。
     *
     * @param player  持有者（对应 R196 的 {@code alj.a}）
     * @param column  列号 0..127（{@code par1}）
     * @param minRow  本次变化的最小行（{@code par2}）
     * @param maxRow  本次变化的最大行（{@code par3}）
     */
    void mite$markColumnDirty(Player player, int column, int minRow, int maxRow);
}
