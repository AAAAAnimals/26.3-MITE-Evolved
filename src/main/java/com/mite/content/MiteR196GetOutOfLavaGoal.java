package com.mite.content;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * canonical {@code EntityAIGetOutOfLava}（O-246 B.1）。
 *
 * <pre>
 * :2        max_path_length = 16
 * :8-11     a(): !RNG.chance_in_16[++random_number_index &amp; 32767] ? false : task_owner.J()
 * :13-40    getMovementPath(): 16 次尝试，每次 dx=int_max%域-16、dy=int_7_minus_3、dz=int_max%域-16（**全局游标**），
 *           上下各最多 8 格找可站立点；取"可通行 &amp;&amp; 下方不可通行 &amp;&amp; 无生物占用"者
 * </pre>
 *
 * <p>与 {@link MiteGetOutOfWaterGoal} 共用同一采样形状（同一 canonical 基类 {@code EntityAIMovementTask}），
 * 差别只在 {@code a()}：这里是 {@code chance_in_16} + **受熔岩伤害**（R196 {@code J()}）。
 */
public final class MiteR196GetOutOfLavaGoal extends MiteMovementGoal {
	private static final int MAX_PATH_LENGTH = 16;

	public MiteR196GetOutOfLavaGoal(PathfinderMob mob) {
		super(mob, 1.0F, true);
	}

	/** canonical {@code :8-11}。 */
	@Override
	public boolean canUse() {
		MiteRngTables rng = MiteRngTables.shared(this.mob.level());

		if (!rng.chanceIn16[++this.randomNumberIndex & 32767]) {
			return false;
		}

		// nn.J:1444; asx.b:101: shrinking, then material-cell intersection (abw:2973).
		return MiteNavigatorFlags.isInsideLavaCells(this.mob);
	}

	/** canonical {@code :13-40}：与 GetOutOfWater 同一采样（顺序 int_max → int_7_minus_3 → int_max）。 */
	@Override
	protected Path getMovementPath() {
		Level level = this.mob.level();
		MiteRngTables rng = MiteRngTables.shared(level);
		int originX = Mth.floor(this.mob.getX());
		int originY = Mth.floor(this.mob.getY());
		int originZ = Mth.floor(this.mob.getZ());
		double bestDistanceSq = 0.0D;
		Path selected = null;
		int domainSize = MAX_PATH_LENGTH * 2 + 1;

		for (int attempt = 0; attempt < 16; attempt++) {
			int dx = rng.intMax[++this.randomNumberIndex & 32767] % domainSize - MAX_PATH_LENGTH;
			int dy = rng.int7Minus3[++this.randomNumberIndex & 32767];
			int dz = rng.intMax[++this.randomNumberIndex & 32767] % domainSize - MAX_PATH_LENGTH;
			int trialX = originX + dx;
			int trialY = originY + dy;
			int trialZ = originZ + dz;

			for (int i = 0; i < 8 && MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY - 1, trialZ, false); i++) {
				trialY--;
			}

			for (int i = 0; i < 8 && !MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY, trialZ, false); i++) {
				trialY++;
			}

			if (MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY, trialZ, false)
					&& !MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY - 1, trialZ, true)
					&& !MiteAiWorld.occupiedByLivingEntity(level, trialX, trialY, trialZ)) {
				double candidateDistanceSq = MiteAiWorld.distSqFromDeltasFloat(dx, dy, dz);
				if (selected != null && candidateDistanceSq >= bestDistanceSq) continue;
				Path path = MiteNavigatorFlags.of(this.mob).findPath(trialX, trialY, trialZ, MAX_PATH_LENGTH);

				if (path != null) {
					Node end = path.getEndNode();

					if (end != null
							&& !MiteAiWorld.isAirOrPassableBlock(level, end.x, end.y - 1, end.z, true)
							&& !MiteAiWorld.occupiedByLivingEntity(level, end.x, end.y, end.z)) {
						double endDistanceSq = MiteAiWorld.distSqFromDeltasFloat(end.x - originX, end.y - originY, end.z - originZ);

						if (selected == null || endDistanceSq < bestDistanceSq) {
							bestDistanceSq = endDistanceSq;
							selected = path;
						}
					}
				}
			}
		}

		if (selected == null && this.mob instanceof MiteSpawnPoint spawn) {
			selected = findPathToward(spawn.mite$spawnX(), spawn.mite$spawnY(), spawn.mite$spawnZ(), MAX_PATH_LENGTH);
		}
		return selected;
	}
}
