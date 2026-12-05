package com.mite.content;

import net.minecraft.world.entity.Mob;

/**
 * O-292/O-295：把 {@code R196DespawnMixin} 的 {@code despawn_counter} 暴露给 mod 代码
 * （canonical 里它是 {@code nn.despawn_counter} 公开字段，多个消费点会直接写它）。
 *
 * <p>已知写点：{@code aci:639-641}（世界生成期水生动物出生 ⇒ {@code -9600}）、
 * {@code MiteSkeletonLord}（{@code -9600}）。
 */
public interface MiteDespawnCounter {
	/** canonical {@code nn.refreshDespawnCounter(v)}：{@code if (counter > v) counter = v;}。 */
	void mite$refreshDespawnCounter(int value);

	/** canonical 直接赋值（如 {@code rp:241} 的 {@code despawn_counter = 0}）。 */
	void mite$setDespawnCounter(int value);

	/** 读当前计数（canonical 里是公开字段 {@code nn.despawn_counter}）。 */
	int mite$getDespawnCounter();

	/** canonical {@code og.t():734-741}（含 {@code tm.t():244-254}）：是否允许消失判定（view 刷新 + 怪物寻路门）。 */
	boolean mite$isDespawnPermitted();

	static void set(Mob mob, int value) {
		if (mob instanceof MiteDespawnCounter counter) {
			counter.mite$setDespawnCounter(value);
		}
	}

	static int get(Mob mob) {
		return mob instanceof MiteDespawnCounter counter ? counter.mite$getDespawnCounter() : 0;
	}

	static boolean isDespawnPermitted(Mob mob) {
		return mob instanceof MiteDespawnCounter counter && counter.mite$isDespawnPermitted();
	}

	static void refresh(Mob mob, int value) {
		if (mob instanceof MiteDespawnCounter counter) {
			counter.mite$refreshDespawnCounter(value);
		}
	}
}
