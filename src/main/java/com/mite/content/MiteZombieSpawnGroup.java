package com.mite.content;

import net.minecraft.world.entity.SpawnGroupData;

/**
 * R196 僵尸出生数据（canonical {@code tw.java:271-305} 的 {@code nosuchclass} 匿名实体数据）。
 *
 * <p>原先这个类型是 {@code com.mite.mixin.ZombieAdultStateMixin} 里的私有静态内部类，
 * 在 mixin 被合并进 {@code Zombie} 之后，引用会变成
 * {@code Zombie$CanonicalZombieGroup$<hash>}——javac 为匿名/内部类生成的合成类不会被 Mixin
 * 复制到目标类，运行期自然刷怪即 {@code NoClassDefFoundError}（2026-10-30 11:48:50 服务端
 * 崩溃：{@code Exception ticking world} → {@code Zombie.finalizeSpawn}）。
 *
 * <p>因此把它提成普通类，mixin 只引用、不声明。
 */
public final class MiteZombieSpawnGroup implements SpawnGroupData {

	/** canonical {@code tw:275-276} 的两个 5% 抽签结果。 */
	public final boolean baby;
	/** canonical {@code tw:275-276} 的两个 5% 抽签结果。 */
	public final boolean villager;

	public MiteZombieSpawnGroup(boolean baby, boolean villager) {
		this.baby = baby;
		this.villager = villager;
	}
}
