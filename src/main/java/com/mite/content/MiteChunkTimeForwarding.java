package com.mite.content;

import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * R196 区块级时间快进书签（canonical {@code adr:33/35} + {@code js:1025-1029} + {@code aee:274/486}）。
 *
 * <p><b>#48 接线步骤 ①（持久化）+ ③（正常 tick 推进）的存取层</b>：
 * <ul>
 *   <li>{@link #last(ChunkAccess)} / {@link #setLast} 对应 {@code adr.last_total_world_time}（默认 0，NBT 键同名）；</li>
 *   <li>{@link #shouldBeSavedOnce} / {@link #setShouldBeSavedOnce} 对应
 *       {@code adr.should_be_saved_once_time_forwarding_is_completed}（消费点 {@code adr:1499}）；</li>
 *   <li>{@link #onChunkTicked} 对应 {@code js:1025-1029}：区块被 tick 时 {@code last == 0 ? current : last + 1}。</li>
 * </ul>
 *
 * <p><b>接线现状（2026-10-13，工单 #48）</b>：①～⑤ 均已接线——① 持久附加（{@link MiteChunkFlags}，随区块 NBT 持久）；
 * ②④ 逐区块回补本体与书签前移（{@link MiteTimeForwardingRuntime}）；③ 正常 tick 推进
 * （{@link com.mite.mixin.MiteChunkBookmarkTickMixin}）；⑤ 补完即存（canonical {@code adr:1499} 门在
 * {@link MiteTimeForwardingRuntime}，写盘后清零见 {@link com.mite.mixin.MiteChunkSaveOnceMixin}，对齐 canonical {@code jr:172}）。
 *
 * <p><b>登记（纯 I/O 差异）</b>：R196 的字段直接自增、不置 {@code modified}；端口用 Fabric 持久附加，
 * {@code setAttached} 会把区块标记 unsaved ⇒ 每 tick 写会令区块 dirty 并随自动保存写盘
 * （R196 {@code adr.needsSaving:1503-1508} 亦周期性重存；**游戏行为一致，仅 I/O 频率差异**）。
 */
public final class MiteChunkTimeForwarding {
	private MiteChunkTimeForwarding() {
	}

	/** canonical {@code adr:33} 默认值 0（未 tick 过的区块）。 */
	public static long last(ChunkAccess chunk) {
		Long value = chunk.getAttached(MiteChunkFlags.LAST_TOTAL_WORLD_TIME);
		return value == null ? 0L : value;
	}

	public static void setLast(ChunkAccess chunk, long value) {
		if (last(chunk) == value) {
			return; // 未变化则不写（Fabric 持久附加写入会置区块 unsaved，省去无意义的重存）
		}

		chunk.setAttached(MiteChunkFlags.LAST_TOTAL_WORLD_TIME, value);
	}

	public static boolean shouldBeSavedOnce(ChunkAccess chunk) {
		return Boolean.TRUE.equals(chunk.getAttached(MiteChunkFlags.SHOULD_BE_SAVED_ONCE_TIME_FORWARDING));
	}

	public static void setShouldBeSavedOnce(ChunkAccess chunk, boolean value) {
		chunk.setAttached(MiteChunkFlags.SHOULD_BE_SAVED_ONCE_TIME_FORWARDING, value);
	}

	/** canonical {@code js:1025-1029}：区块被 tick 时推进书签（0 → 当前总世界时间；否则 +1）。 */
	public static void onChunkTicked(ChunkAccess chunk, long currentTotalWorldTime) {
		long last = last(chunk);
		setLast(chunk, last == 0L ? currentTotalWorldTime : last + 1L);
	}
}
