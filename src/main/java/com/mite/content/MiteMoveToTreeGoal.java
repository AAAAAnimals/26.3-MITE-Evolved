package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * R196 {@code EntityAIMoveToTree}（{@code EntityAIMoveToTree.java:1-84}）的现代等价 goal：
 * 燃烧中的生物以 1/40 概率走向「附近有玩家站在高处」的原木，并在取到路径的**同一刻**写入
 * 「提高蔓延火焰概率」计数 100（{@code og:208-210} 的 {@code increased_chance_of_spreading_fire_countdown}）。
 *
 * <p>逐条对应：
 * <ul>
 *   <li>构造：{@code EntityAIMovementTask(task_owner, movement_speed, false)}（{@code :2-4}）⇒
 *       {@code super(mob, speed, false)}。</li>
 *   <li>{@code a()}（shouldExecute，{@code :6-9}）：{@code task_owner.aD().nextInt(40) > 0 ? false : af()}。
 *       {@code af()} = {@code nn.isBurning()}（{@code nn.java:2155}）⇒ 现代 {@code isOnFire()}。
 *       <b>注意：这里每次求值都消费一次实体 RNG 的 {@code nextInt(40)}（39/40 提前返回）</b>，
 *       不能改成「先判燃烧再抽随机」。</li>
 *   <li>{@code getMovementPath()}（{@code :11-73}）：候选 ≤8、水平半径 16、垂直半径 16/4=4、方块 id =
 *       原木（{@code aqz.O.cF} ⇒ 现代 {@code BlockTags.LOGS}）；逐个候选遍历全部玩家，跳过旁观/锦标赛/
 *       死亡/生命 &lt;= 0，要求玩家脚所在 y 严格落在 {@code (log_y + 2, log_y + 9)}，水平距离平方 &lt;= 32，
 *       然后取 {@code getPathToXYZ(candidate, 16)}，路径终点距候选 &lt; 2.0 才写入计数 100 并返回该路径。</li>
 *   <li>{@code b()}（{@code :75-78}）= {@code !navigator.g()}（无卡住检查）⇒ 覆写
 *       {@code canContinueToUse()} 为 {@code !navigation.isDone()}。</li>
 *   <li>{@code d()}（{@code :80-83}）= 只调 {@code navigator.h()}（不再恢复基类的避水标志）⇒ 覆写
 *       {@code stop()} 只停导航，保留 canonical 的这个怪癖。</li>
 * </ul>
 *
 * <p><b>接线点</b>：计数写入走 {@link MiteFireSpreadingState#mite$setIncreasedFireSpreadTicks(int)}
 * （接口实现见 {@code com.mite.mixin.EntityFireProtectionMixin}，字段 {@code mite$increasedFireSpreadTicks}）；
 * 读点在 {@code EntityFireProtectionMixin.baseTick} TAIL（{@code EntityFireProtectionMixin.java:33-36}
 * 调 {@code MiteFireSpread.spreadFromEntity(entity, mite$increasedFireSpreadTicks)}），
 * 递减对应 {@code og.java:208-210}。本类不持有状态、不抽额外随机。
 */
public class MiteMoveToTreeGoal extends MiteMovementGoal {
	/** 候选上限（{@code EntityAIMoveToTree:13}）。 */
	private static final int MAX_CANDIDATES = 8;
	/** 水平搜索半径（{@code :18}）。 */
	private static final int MAX_DISTANCE = 16;
	/** 垂直搜索半径（{@code :27} 的 {@code max_distance / 4}）。 */
	private static final int VERTICAL_RANGE = MAX_DISTANCE / 4;

	public MiteMoveToTreeGoal(PathfinderMob mob, float movementSpeed) {
		super(mob, movementSpeed, false);
	}

	@Override
	public boolean canUse() {
		// EntityAIMoveToTree:8 —— 先消费 nextInt(40)，其余 39/40 直接 false
		if (this.mob.getRandom().nextInt(40) > 0) {
			return false;
		}

		return this.mob.isOnFire();
	}

	@Override
	protected Path getMovementPath() {
		Level level = this.mob.level();
		int[] candidateX = new int[MAX_CANDIDATES];
		int[] candidateY = new int[MAX_CANDIDATES];
		int[] candidateZ = new int[MAX_CANDIDATES];
		double[] candidateDistanceSq = new double[MAX_CANDIDATES];
		int candidates = nearestLogCandidates(level, candidateX, candidateY, candidateZ, candidateDistanceSq);

		if (candidates == 0) {
			return null;
		}

		for (int candidateIndex = 0; candidateIndex < candidates; candidateIndex++) {
			int x = candidateX[candidateIndex];
			int y = candidateY[candidateIndex];
			int z = candidateZ[candidateIndex];

			for (Player player : level.players()) {
				// EntityAIMoveToTree:47-52 —— 非幽灵、非锦标赛、非死亡、生命 > 0
				if (player.isSpectator() || player.isDeadOrDying() || player.getHealth() <= 0.0F) {
					continue;
				}

				int footBlockY = Mth.floor(player.getY());

				// :51-52 —— 玩家脚部方块 y 严格在 (log_y + 2, log_y + 9)
				if (footBlockY <= y + 2 || footBlockY >= y + 9) {
					continue;
				}

				// :53-56 —— 水平距离平方 <= 32（32 = 约 5.66 格）
				int dx = Mth.floor(player.getX()) - x;
				int dz = Mth.floor(player.getZ()) - z;

				if (dx * dx + dz * dz > 32) {
					continue;
				}

				// :57-59 —— getPathToXYZ(candidate, max_distance)
				Path path = MiteNavigatorFlags.of(this.mob).findPath(x, y, z, MAX_DISTANCE);

				if (path == null) {
					continue;
				}

				Node end = path.getEndNode();

				if (end == null) {
					continue;
				}

				// :62 —— 终点距候选 < 2.0 才接受
				double ex = end.x - x;
				double ey = end.y - y;
				double ez = end.z - z;

				if (ex * ex + ey * ey + ez * ez < 2.0) {
					// :63 —— increased_chance_of_spreading_fire_countdown = 100
					if (this.mob instanceof MiteFireSpreadingState state) {
						state.mite$setIncreasedFireSpreadTicks(100);
					}

					return path;
				}
			}
		}

		return null;
	}

	/** EntityAIMoveToTree:75-78 —— 只看导航是否结束，不做卡住检查。 */
	@Override
	public boolean canContinueToUse() {
		return !this.mob.getNavigation().isDone();
	}

	/** EntityAIMoveToTree:80-83 —— canonical 覆写只停导航，不恢复基类的避水标志。 */
	@Override
	public void stop() {
		this.mob.getNavigation().stop();
	}

	/**
	 * {@code abw.getNearestBlockCandidates(u, v + P*0.75, w, 16, 4, 8, block_ids, ...)}
	 * （{@code EntityAIMoveToTree:20-34}）：在水平 ±16、垂直 ±4 内取距中心最近的至多 8 个原木，
	 * 按距离升序写入数组，返回数量。中心 y = 脚 + 身高 * 0.75（{@code :24} 的 {@code P * 0.75F}）。
	 */
	private int nearestLogCandidates(Level level, int[] outX, int[] outY, int[] outZ, double[] outDistanceSq) {
		int originX = Mth.floor(this.mob.getX());
		int originY = Mth.floor(this.mob.getY() + this.mob.getBbHeight() * 0.75F);
		int originZ = Mth.floor(this.mob.getZ());
		int found = 0;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

		for (int dy = -VERTICAL_RANGE; dy <= VERTICAL_RANGE; dy++) {
			for (int dx = -MAX_DISTANCE; dx <= MAX_DISTANCE; dx++) {
				for (int dz = -MAX_DISTANCE; dz <= MAX_DISTANCE; dz++) {
					if (!level.getBlockState(cursor.set(originX + dx, originY + dy, originZ + dz)).is(BlockTags.LOGS)) {
						continue;
					}

					double distanceSq = (double) dx * dx + (double) dy * dy + (double) dz * dz;
					int insertAt = found;

					while (insertAt > 0 && outDistanceSq[insertAt - 1] > distanceSq) {
						insertAt--;
					}

					if (insertAt >= MAX_CANDIDATES) {
						continue;
					}

					int moveTo = Math.min(found, MAX_CANDIDATES - 1);

					for (int i = moveTo; i > insertAt; i--) {
						outX[i] = outX[i - 1];
						outY[i] = outY[i - 1];
						outZ[i] = outZ[i - 1];
						outDistanceSq[i] = outDistanceSq[i - 1];
					}

					outX[insertAt] = originX + dx;
					outY[insertAt] = originY + dy;
					outZ[insertAt] = originZ + dz;
					outDistanceSq[insertAt] = distanceSq;

					if (found < MAX_CANDIDATES) {
						found++;
					}
				}
			}
		}

		return found;
	}
}
