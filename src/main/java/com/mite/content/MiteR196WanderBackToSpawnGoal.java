package com.mite.content;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.pathfinder.Path;

/**
 * canonical {@code EntityAIWanderBackToSpawnPoint}（O-246 B.2）。
 *
 * <pre>
 * :6-9    a(): task_owner.aD().nextInt(40) &lt;= 0 &amp;&amp; !(getDistanceSqToSpawnPoint() &lt; 64.0)   // 每扫描一次
 * :11-14  getMovementPath(): findPathTowardXYZ(spawn_x, spawn_y, spawn_z, 16, true)
 * :16-19  b(): getDistanceSqToSpawnPoint() &lt; 64.0 ? false : super.b()
 * </pre>
 *
 * <p>与 {@link MiteR196WitchRoamingGoal} 区分：本 goal 是"**回到**出生点"，女巫那个是"**远离**出生点"。
 */
public final class MiteR196WanderBackToSpawnGoal extends MiteMovementGoal {
	private static final int MAX_PATH_LENGTH = 16;
	private static final double STOP_DISTANCE_SQ = 64.0D;

	public MiteR196WanderBackToSpawnGoal(PathfinderMob mob, boolean swimIfNecessary) {
		super(mob, 1.0F, swimIfNecessary);
	}

	/** canonical {@code :6-9}。 */
	@Override
	public boolean canUse() {
		if (!(this.mob instanceof MiteSpawnPoint)) {
			return false;
		}

		return this.mob.getRandom().nextInt(40) <= 0 && !(distanceSqToSpawn() < STOP_DISTANCE_SQ);
	}

	/** canonical {@code :11-14}。 */
	@Override
	protected Path getMovementPath() {
		if (!(this.mob instanceof MiteSpawnPoint spawn)) {
			return null;
		}

		return findPathToward(spawn.mite$spawnX(), spawn.mite$spawnY(), spawn.mite$spawnZ(), MAX_PATH_LENGTH);
	}

	/** canonical {@code :16-19}：回到 8 格内即停。 */
	@Override
	public boolean canContinueToUse() {
		return distanceSqToSpawn() < STOP_DISTANCE_SQ ? false : super.canContinueToUse();
	}

	/** R196 {@code nn.getDistanceSqToSpawnPoint}：实体位置减整数出生点字段（nn.java:2535-2536）。 */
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
