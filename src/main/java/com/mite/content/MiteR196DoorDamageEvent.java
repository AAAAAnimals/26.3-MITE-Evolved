package com.mite.content;

/**
 * R196 的「AI 破门进度」音效/粒子事件载体。
 *
 * <p>canonical 生产端 {@code pj.java:45}：门类方块每 20 tick 被打一次时发
 * {@code world.e(2001, x, y, z, block.cF + (metadata << 12) + SFX_2001_SUPPRESS_SOUND + SFX_2001_FOR_AI_BREAK_DOOR)}
 * —— 同时置位 {@code bfl.java:86-90} 的位 17（抑制破坏声）与位 19（用「传送门受损」粒子替代普通碎块粒子）；
 * 真正的破坏（{@code pj.java:67}）则发不带任何标志位的 2001，由 {@code beh.java:176-233} 的普通路径处理。
 *
 * <p>canonical 客户端分派 {@code bfl.java:2587-2636}：解析出位 19 后走
 * {@code beh.java:152-174 addBlockDestroyEffectsForPortalDamage}：先确认 {@code alg.isWoodenPortal(block_id)}
 * （门 / 栅栏门 / 活板门，{@code alg.java:198-200}），再按方块 AABB 取 4 个随机点造粒子，
 * 速度 {@code (sample - center)} 的 x/z 各乘 0.4、y 置 0；位 17 则跳过 break 音。
 *
 * <p>26.3 的 2001 数据就是方块状态 id（{@code LevelEventHandler.java:293-301}
 * {@code Block.stateById(data)}），位 16 以上会破坏状态解码，没有空闲位可塞标志。
 * 因此改用**独立事件 id** {@link #ID} 承载「抑制声 + 破门粒子」这一组合语义（数据仍是状态 id）：
 * 服务端只在 {@code pj:45} 的等价位置改发本 id，客户端专属分派重建 canonical 行为。
 * 该 id 落在 26.3 未定义的区间（原版最大 3011 级；仓内 {@link MiteSilkGlassEvent#ID}=20114 已占一个），不会被原版误处理。
 *
 * <p><b>跨窗依赖（IR-007）</b>：本类只负责 {@code pj:45} 这一个站点（位 17+19 组合）。canonical 的其它三处带位生产点
 * ——{@code abw.java:1211-1218}（SUPPRESS_SOUND|WAS_NOT_LEGAL）、{@code bdc.java:85-88}、{@code jw.java:142-145}
 * ——由 W02 的独立事件 id 20111/20112/20113 承载（{@code R196SilkGlassBreakMixin} + {@code R196SilkGlassSoundMixin}，
 * 见 {@code COORD-20261027/integration-requests.json} 的 IR-007）。因此「20111..20115 五个 id 互不冲突」这一结论
 * 只有在 IR-007 落地后才成立；本类自身不依赖 IR-007 的代码，只在事件 id 分配上与之共享区间。
 */
public final class MiteR196DoorDamageEvent {
	/** AI 破门进度 tick 的破坏事件（替代 2001；隐含 SFX_2001_SUPPRESS_SOUND + SFX_2001_FOR_AI_BREAK_DOOR）。 */
	public static final int ID = 20115;

	private MiteR196DoorDamageEvent() {
	}
}
