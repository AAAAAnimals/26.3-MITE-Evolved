package com.mite.content;

/**
 * R196 用 2001 事件数据的**空闲高位**承载「这次破坏的特殊语义」：
 *
 * <pre>
 * bfl.java:86-88   SFX_2001_WAS_SILK_HARVESTED = 16   （位 16）
 *                  SFX_2001_SUPPRESS_SOUND     = 17   （位 17）
 *                  SFX_2001_WAS_NOT_LEGAL      = 18   （位 18）
 * jw.java:140-145  玩家破坏：data = block_id + (meta&lt;&lt;12)，精准采集时 data |= bit16
 * abw.java:1209-1218 通用破坏链：{@code boolean silent &= suppress_sound;}、{@code boolean not_legal = ...}
 *                  ⇒ data |= bit17 / bit18，再 levelEvent(2001, x,y,z, data)
 * bfl.java:2591-2598 客户端解码：was_silk_harvested / suppress_sound / was_not_legal 三个位
 * </pre>
 *
 * <p>26.3 的 2001 数据就是方块状态 id（{@code Block.stateById(data)}，{@code LevelEventHandler.java:294}），
 * 没有可用的空闲位（位 16 会破坏状态解码）。因此改用**独立事件 id** 承载同一语义：服务端在对应场景改发本类的 id，
 * 客户端专属分派（{@code com.mite.mixin.client.R196SilkGlassSoundMixin}）据此还原声音与粒子。
 * 这些 id 落在 26.3 未定义的区间（现有最大为 3011 级），不会被原版误处理。
 *
 * <p>位 17 与位 18 可以同时置位（典型：{@code BlockFalling.java:116} 落沙把方块压碎的破坏
 * {@code C.checkForCrush} 同时要求「不播声音」与「非合法（雪块用专用碎屑粒子）」），
 * 所以额外给一个**组合 id** {@link #ID_CRUSH_SILENT_NOT_LEGAL}：一次事件同时表达两位，
 * 避免「两个事件各画一次碎屑」把粒子数翻倍。
 */
public final class MiteSilkGlassEvent {
	/** 精准采集玻璃类方块时的破坏事件（替代 2001，对应位 16）。 */
	public static final int ID = 20114;

	/** 静音破坏（对应位 17）：不播破坏声，碎屑照画。 */
	public static final int ID_SUPPRESS_SOUND = 20113;

	/** 非合法破坏（对应位 18）：正常播破坏声；雪层改用专用碎屑粒子（{@code beh.java:120-150}）。 */
	public static final int ID_NOT_LEGAL = 20112;

	/** 静音 + 非合法（位 17|18 同时置位，落沙压碎方块的典型场景）。 */
	public static final int ID_CRUSH_SILENT_NOT_LEGAL = 20111;

	private MiteSilkGlassEvent() {
	}
}
