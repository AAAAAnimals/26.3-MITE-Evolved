package com.mite.content;

import java.util.EnumSet;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * R196 {@code EntityAIMovementTask}（{@code EntityAIMovementTask.java:1-89}）的现代等价基类。
 *
 * <p>语义：构造时 {@code random_number_index = task_owner.ab.nextInt()}、{@code a(1)}（仅 MOVE 位）；
 * {@code c()}（start）重置「未移动计数」、阈值 {@code 30 + nextInt(20)}、记录 {@code normally_avoids_water = navigator.a()}、
 * 取路径；若路径无效且「平时避水」且允许游泳 → 临时 {@code navigator.a(false)} 重取；随后 {@code navigator.a(path, speed)}。
 * {@code e()}（tick）维持速度并检查是否卡住；{@code b()}（continue）= 未卡住且导航未结束；{@code d()}（stop）= 停止并恢复避水标志。
 *
 * <p><b>登记（适配）</b>：{@code navigator.a()/a(bool)} 的「避水」标志与 {@code rf.java:11-14} 的 j/k/l/m 四标志
 * 由 {@link MiteNavigatorFlags} 承载（{@code getPathToXYZ(x,y,z,max)} 亦经其 {@code findPath}，含 {@code rf.l()} 入口门
 * 与 {@code alg.java:30-32} 的 32 格上限）；卡住阈值/速度语义一致。
 */
public abstract class MiteMovementGoal extends Goal {
	protected final PathfinderMob mob;
	protected final double movementSpeed;
	protected final boolean swimIfNecessary;
	protected int randomNumberIndex;

	private int lastX;
	private int lastZ;
	private int notMovedCounter;
	private int notMovedThreshold;
	private boolean normallyAvoidsWater;
	private MiteNavigatorFlags navigatorFlags;


	protected MiteMovementGoal(PathfinderMob mob, float movementSpeed, boolean swimIfNecessary) {
		this.mob = mob;
		this.movementSpeed = movementSpeed;
		this.swimIfNecessary = swimIfNecessary;
		this.randomNumberIndex = mob.getRandom().nextInt();
		setFlags(EnumSet.of(Flag.MOVE));
	}

	protected abstract Path getMovementPath();

	protected double getMovementSpeed() {
		return this.movementSpeed;
	}

	@Override
	public void start() {
		this.lastX = Mth.floor(this.mob.getX());
		this.lastZ = Mth.floor(this.mob.getZ());
		this.notMovedCounter = 0;
		this.notMovedThreshold = 30 + this.mob.getRandom().nextInt(20);
		// EntityAIMovementTask.c():50 `normally_avoids_water = this.task_owner.k().a()`（rf.java:26-28 ⇒ 标志 l）
		this.navigatorFlags = MiteNavigatorFlags.of(this.mob).install();
		this.normallyAvoidsWater = this.navigatorFlags.avoidsWater();
		Path path = this.getMovementPath();
		boolean pathValid = pathIsUsable(path);
		if (!pathValid && this.normallyAvoidsWater && this.swimIfNecessary) {
			// EntityAIMovementTask.c():66 `this.task_owner.k().a(false)` —— 临时把 l 置 false 后重取一条路径
			this.navigatorFlags.setAvoidsWater(false);
			path = this.getMovementPath();
		}
		this.mob.getNavigation().moveTo(path, this.getMovementSpeed()); // canonical :70 k().a(path, speed)
	}

	@Override
	public void tick() {
		this.mob.getNavigation().setSpeedModifier(getMovementSpeed());
		checkIfTaskOwnerHasMoved();
	}

	@Override
	public boolean canContinueToUse() {
		return !taskOwnerIsStuck() && !this.mob.getNavigation().isDone();
	}

	@Override
	public void stop() {
		this.mob.getNavigation().stop();
		// EntityAIMovementTask.d():87 `this.task_owner.k().a(this.normally_avoids_water)` —— 无条件恢复 l
		if (this.navigatorFlags != null) {
			this.navigatorFlags.setAvoidsWater(this.normallyAvoidsWater);
		}
	}

	/** R196 {@code EntityAIMovementTask.c():51-68}：路径非空且终点距实体 ≥1.0 方视为有效。 */
	private boolean pathIsUsable(Path path) {
		if (path == null) {
			return false;
		}
		Node end = path.getEndNode();
		if (end == null) {
			return false;
		}
		double dx = this.mob.getX() - end.x;
		double dy = this.mob.getY() - end.y;
		double dz = this.mob.getZ() - end.z;
		return dx * dx + dy * dy + dz * dz >= 1.0;
	}

	private void checkIfTaskOwnerHasMoved() {
		int x = Mth.floor(this.mob.getX());
		int z = Mth.floor(this.mob.getZ());
		if (x == this.lastX && z == this.lastZ) {
			this.notMovedCounter++;
		} else {
			this.lastX = x;
			this.lastZ = z;
			this.notMovedCounter = 0;
		}
	}

	/** canonical {@code EntityAIMovementTask.taskOwnerIsStuck()}；子类（{@code EntityAIFleeAttackerOrPanic.e()}）需要读它。 */
	protected boolean taskOwnerIsStuck() {
		return this.notMovedCounter > this.notMovedThreshold;
	}

	/**
	 * R196 {@code abw.findEntityPathAwayFromXYZ:4763-4811}（{@code og.findPathAwayFromXYZ:1296-1298}，
	 * {@code use_navigator=true}）逐式：局部索引（世界 Random 播种）在共享表上 16 次采样候选点，
	 * 落点按「距 (x,y,z) ≥ min 且比已选最远更远」打分，取导航路径终点满足同条件者。
	 *
	 * <p>{@code RNG.int_max}/{@code RNG.int_7_minus_3} 以 {@link MiteRngTables} 承载；
	 * {@code isAirOrPassableBlock} 以 {@link MiteAiWorld} 承载（#37）。
	 */
	protected Path findPathAwayFrom(int x, int y, int z, int minDistance, int maxDistance) {
		Level level = this.mob.level();
		int entityX = Mth.floor(this.mob.getX());
		int entityY = Mth.floor(this.mob.getY());
		int entityZ = Mth.floor(this.mob.getZ());
		int minDistanceSq = minDistance * minDistance;
		double furthestDistanceSq = distanceSqFromDeltas(entityX - x, entityY - y, entityZ - z);
		Path selectedPath = null;
		MiteRngTables rng = MiteRngTables.shared(level);
		int randomNumberIndex = level.getRandom().nextInt(); // R196 abw:4770：局部索引（非实例字段）
		int domainSize = maxDistance * 2 + 1;

		for (int attempt = 0; attempt < 16; attempt++) {
			randomNumberIndex++;
			int dx = rng.intMax[randomNumberIndex & 32767] % domainSize - maxDistance;
			int dy = rng.int7Minus3[++randomNumberIndex & 32767];
			randomNumberIndex++;
			int dz = rng.intMax[randomNumberIndex & 32767] % domainSize - maxDistance;
			int trialX = entityX + dx;
			int trialY = entityY + dy;
			int trialZ = entityZ + dz;

			for (int i = 0; i < 8 && MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY - 1, trialZ, false); i++) {
				trialY--;
			}

			for (int i = 0; i < 8 && !MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY, trialZ, false); i++) {
				trialY++;
			}

			double distanceFromXyzSq = distanceSqFromDeltas(trialX - x, trialY - y, trialZ - z);

			if (distanceFromXyzSq >= minDistanceSq && distanceFromXyzSq > furthestDistanceSq) {
				Path path = MiteNavigatorFlags.of(this.mob).findPath(trialX, trialY, trialZ, maxDistance);

				if (path != null && path.getEndNode() != null) {
					Node end = path.getEndNode();
					double endDistanceSq = distanceSqFromDeltas(end.x - x, end.y - y, end.z - z);

					if (endDistanceSq >= minDistanceSq && endDistanceSq > furthestDistanceSq) {
						furthestDistanceSq = endDistanceSq;
						selectedPath = path;
					}
				}
			}
		}

		return selectedPath;
	}

	/**
	 * R196 {@code abw.findEntityPathTowardXYZ:4714-4761}（{@code og.findPathTowardXYZ}，
	 * {@code EntityAIGetOutOfWater:71}/{@code EntityAIGetOutOfLava:63}/{@code EntityAIWanderBackToSpawnPoint:13}）：
	 * 同 {@link #findPathAwayFrom} 的局部索引采样，但以「距 (x,y,z) **更近**者」为最优。
	 */
	protected Path findPathToward(int x, int y, int z, int maxDistance) {
		Level level = this.mob.level();
		int entityX = Mth.floor(this.mob.getX());
		int entityY = Mth.floor(this.mob.getY());
		int entityZ = Mth.floor(this.mob.getZ());
		double shortestDistanceSq = distanceSqFromDeltas(entityX - x, entityY - y, entityZ - z);
		Path selectedPath = null;
		MiteRngTables rng = MiteRngTables.shared(level);
		int randomNumberIndex = level.getRandom().nextInt(); // R196 abw:4720：局部索引
		int domainSize = maxDistance * 2 + 1;

		for (int attempt = 0; attempt < 16; attempt++) {
			randomNumberIndex++;
			int dx = rng.intMax[randomNumberIndex & 32767] % domainSize - maxDistance;
			int dy = rng.int7Minus3[++randomNumberIndex & 32767];
			randomNumberIndex++;
			int dz = rng.intMax[randomNumberIndex & 32767] % domainSize - maxDistance;
			int trialX = entityX + dx;
			int trialY = entityY + dy;
			int trialZ = entityZ + dz;

			for (int i = 0; i < 8 && MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY - 1, trialZ, false); i++) {
				trialY--;
			}

			for (int i = 0; i < 8 && !MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY, trialZ, false); i++) {
				trialY++;
			}

			double distanceToXyzSq = distanceSqFromDeltas(trialX - x, trialY - y, trialZ - z);

			if (distanceToXyzSq < shortestDistanceSq) {
				Path path = MiteNavigatorFlags.of(this.mob).findPath(trialX, trialY, trialZ, maxDistance);

				if (path != null && path.getEndNode() != null) {
					Node end = path.getEndNode();
					double endDistanceSq = distanceSqFromDeltas(end.x - x, end.y - y, end.z - z);

					if (endDistanceSq < shortestDistanceSq) {
						shortestDistanceSq = endDistanceSq;
						selectedPath = path;
					}
				}
			}
		}

		return selectedPath;
	}

	/** R196 {@code abw.getDistanceSqFromDeltas}。 */
	private static double distanceSqFromDeltas(double dx, double dy, double dz) {
		return dx * dx + dy * dy + dz * dz;
	}
}
