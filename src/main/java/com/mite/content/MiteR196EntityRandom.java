package com.mite.content;

import java.util.Collections;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;

/**
 * R196 的**每实体独立随机源**。
 *
 * <p>canonical 依据（{@code reference/MITE-R196-verified-src/nn.java}）：</p>
 * <ul>
 *   <li>{@code nn.java:54} {@code protected Random ab;} —— 实体自带一个 {@link Random} 字段；</li>
 *   <li>{@code nn.java:104} {@code this.ab = new Random();} —— 在实体构造器里**新建**（无参 = 时间种子），
 *       与该世界的共享随机（{@code abw.s} / {@code World.rand}）**完全独立**。</li>
 * </ul>
 *
 * <p>消费点举例：{@code ss.java:770-772}（爆炸给掉落物的速度抖动，每件物品 3 次 {@code nextFloat}）、
 * {@code nn.java:671-673/709-711}（粒子随机）。因为 {@code ab} 是每实体独立的，canonical 的爆炸
 * **不会**从世界随机流里抽这 3 次；26.3 的 {@code Entity.getRandom()} 返回的是 {@code level.getRandom()}
 * （共享世界随机），直接用它会让世界随机流错位。此类为每个实体补回一个独立 {@link Random}，
 * 使「抽在哪个 RNG 上」与 canonical 一致。</p>
 *
 * <p>生命周期：{@link WeakHashMap} 以实体为键，实体被回收即条目消失（不泄漏、不需要显式清理）。
 * 种子语义与 canonical 相同（无参 {@code new Random()}，不追求跨存档可复现）。</p>
 */
public final class MiteR196EntityRandom {
	private static final Map<Entity, Random> RANDOMS = Collections.synchronizedMap(new WeakHashMap<>());

	private MiteR196EntityRandom() {
	}

	/** 取（必要时创建）该实体自己的随机源，等价于 canonical {@code entity.ab}。 */
	public static Random of(Entity entity) {
		return RANDOMS.computeIfAbsent(entity, ignored -> new Random());
	}
}
