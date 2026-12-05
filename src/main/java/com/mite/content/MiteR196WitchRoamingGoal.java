package com.mite.content;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;

import java.util.EnumSet;

/**
 * canonical {@code EntityAIWitchRoaming}（O-246 B.3）。
 *
 * <pre>
 * :4-7   构造：this.a(1) = MOVE
 * :9-14  a(): !world.v()（**白天不跑**，v()=abw:1681-1684）&amp;&amp; !isPlayerNearby(spawn,16.0) &amp;&amp; nextInt(100) &lt;= 0
 * :16-24 b(): !world.v() &amp;&amp; !(distSq &gt; 4096.0) &amp;&amp; !isPlayerNearby(spawn,16.0) &amp;&amp; nextInt(4000) != 0
 *              ? !navigator.g() : false
 * :26-29 c(): navigator.a(findPathAwayFromXYZ(spawn, 16, 48, true), 1.0)
 * :31-34 d(): navigator.h()
 * </pre>
 *
 * <p><b>节拍</b>：{@code a()} 每 **3 tick** 扫描一次（{@code nextInt(100)}）；{@code b()} 是
 * {@code canContinueToUse}，**每 tick** 一次（{@code nextInt(4000)}）——两者不可混算。
 * <p>注意：{@code c()} 是"**远离**出生点"，与 {@link MiteR196WanderBackToSpawnGoal}（回到出生点）不是一回事。
 */
public final class MiteR196WitchRoamingGoal extends MiteMovementGoal {
	private static final double PLAYER_RADIUS = 16.0D;
	private static final double MAX_DISTANCE_SQ = 4096.0D;

	public MiteR196WitchRoamingGoal(PathfinderMob mob) {
		super(mob, 1.0F, true);
		this.setFlags(EnumSet.of(Goal.Flag.MOVE));   // canonical :6 `this.a(1)`
	}

	/** 本类只用 start() 的 findPathAwayFrom；基类 abstract 需要一个实现。 */
	@Override
	protected Path getMovementPath() {
		return null;
	}

	/** canonical {@code :9-14}。 */
	@Override
	public boolean canUse() {
		if (this.isDay() || this.isPlayerNearby()) {
			return false;
		}

		return this.mob.getRandom().nextInt(100) <= 0;
	}

	/** canonical {@code :16-24}：短路顺序照抄（!day → dist → player → nextInt(4000) → nav）。 */
	@Override
	public boolean canContinueToUse() {
		if (this.isDay() || this.distanceSqToSpawn() > MAX_DISTANCE_SQ || this.isPlayerNearby()) {
			return false;
		}

		if (this.mob.getRandom().nextInt(4000) == 0) {
			return false;
		}

		return !this.mob.getNavigation().isDone();
	}

	/** canonical {@code :26-29}：走向"远离出生点"的路径。 */
	@Override
	public void start() {
		if (!(this.mob instanceof MiteSpawnPoint spawn)) {
			return;
		}

		Path path = findPathAwayFrom(spawn.mite$spawnX(), spawn.mite$spawnY(), spawn.mite$spawnZ(), 16, 48);

		if (path != null) {
			this.mob.getNavigation().moveTo(path, 1.0D);
		}
	}

	/** canonical {@code :31-34}。 */
	@Override
	public void stop() {
		this.mob.getNavigation().stop();
	}

	private boolean isDay() {
		return this.mob.level().dimensionType().hasSkyLight() && this.mob.level().getSkyDarken() == 0;
	}

	private boolean isPlayerNearby() {
		if (!(this.mob instanceof MiteSpawnPoint spawn)) {
			return false;
		}

		return this.mob.level().getNearestPlayer(
				spawn.mite$spawnX() + 0.5D, spawn.mite$spawnY() + 0.5D, spawn.mite$spawnZ() + 0.5D,
				PLAYER_RADIUS, false) != null;
	}

	private double distanceSqToSpawn() {
		if (!(this.mob instanceof MiteSpawnPoint spawn)) {
			return Double.MAX_VALUE;
		}

		double dx = this.mob.getX() - spawn.mite$spawnX();
		double dy = this.mob.getY() - spawn.mite$spawnY();
		double dz = this.mob.getZ() - spawn.mite$spawnZ();
		return dx * dx + dy * dy + dz * dz;
	}
}
