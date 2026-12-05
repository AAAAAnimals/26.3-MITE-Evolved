package com.mite.content;

import net.minecraft.world.entity.LivingEntity;

/**
 * R196 {@code th} 接口（{@code th.java:1 extends nl} + {@code canSpawnInShallowWater()}）的**目标判定镜像**（F-0824）。
 *
 * <p>canonical {@code sb.java:11} 的雪傀儡目标选择器是 {@code new qy(this, og.class, 0, true, false, th.a)}，
 * 其中 {@code ti.java:1-6} 的 {@code th.a} 为 {@code nn instanceof th}。R196 里实现 {@code th} 的类不是
 * 「所有 EntityMob」：{@code EntityCubic}（方块系）、{@code EntityHellhound}、{@code sk}（蜘蛛族）、
 * {@code tj}（恶魂）、{@code tm}（抽象，子类含 {@code EntityAnimalWatcher}/{@code tf} 爬行者/{@code tq} 蠹虫/
 * {@code tr} 骷髅/{@code tw} 僵尸）。
 *
 * <p>本类的白名单与 {@code com.mite.content.MiteAchievementGrant} 的私有 {@code isR196ThMonster}
 * （其在 {@code jv:818-821}/成就 {@code uf:1729-1733} 链上已按同一 canonical 集合落地）逐项相同；两处共享同一
 * canonical 依据，改动其一时必须同步另一处。
 *
 * <p><b>未游戏验证</b>。
 */
public final class MiteR196ThTargets {
	private MiteR196ThTargets() {
	}

	/** canonical {@code th.a.a(nn)}：{@code entity instanceof th}（含 {@code og} 的窄化由调用方目标类提供）。 */
	public static boolean isThTarget(LivingEntity entity) {
		// F5-11: R196 th (IMob) = tm(all EntityMob subclasses incl. enderman/witch/blaze/wither/pigzombie) + sk dragon + tj ghast + EntityCubic + EntityHellhound.
		// 26.3 Enemy is implemented by Monster/Slime/Ghast/EnderDragon; MITE hellhound extends Wolf so listed explicitly.
		return entity instanceof net.minecraft.world.entity.monster.Enemy
				|| entity instanceof com.mite.content.MiteHellhound;
	}
}