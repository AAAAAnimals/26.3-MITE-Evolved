package com.mite.content;

/**
 * O-306（FS-BUCKET-01）：R196 的"手持物因熔毁消失后 1500ms 内不自动拾取"载体
 * （canonical {@code jv.prevent_item_pickup_due_to_held_item_breaking_until}，由
 * {@code wr:57-66} 在古金属桶熔毁且手持清空时设置为 {@code System.currentTimeMillis() + 1500L}）。
 *
 * <p>判断点：{@code ItemEntity.playerTouch}（= 现代拾取入口）；写入点：桶熔毁分支。
 */
public interface MitePickupGate {
	void mite$setPickupBlockedUntil(long epochMillis);

	long mite$getPickupBlockedUntil();
}
