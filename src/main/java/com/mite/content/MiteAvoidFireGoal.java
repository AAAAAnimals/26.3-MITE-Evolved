package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * R196 {@code EntityAIAvoidFire.java:1-100}（{@code EntityAIMovementTask} 子类）的现代等价。
 *
 * <p>canonical 结构：
 * <ul>
 *   <li>{@code a():21-27}：{@code ab.nextInt(10) > 0} ⇒ 直接用 false（**每次扫描抽一次**；选择器层 3 tick 扫描一次，见 R196GoalSweepCadenceMixin）；
 *       否则 {@code !isHarmedByFire() ? false : blockTypeIsNearTo(fire, u,v,w, 8, 8/4=2)}；</li>
 *   <li>{@code getMovementPath():55-98}：先用 {@code getNearestBlockCandidates(u, v+P*0.75F, w, 16, 4, 16, {fire})}
 *       收集最近的 16 个火方块（螺旋到达顺序）；0 个 ⇒ null；</li>
 *   <li>基准点 = {@code (floor(u), floor(v), floor(w))}（**脚下**，不是探测用的 0.75 点）；
 *       基准 "离最近火的距离²" 作为初始最优；</li>
 *   <li>16 次尝试：{@code int_max[++idx]%17−8} / {@code int_7_minus_3[++idx]} / {@code int_max[++idx]%17−8}，
 *       先向下探 8 格、再向上探 8 格（{@code isAirOrPassableBlock(..., false)}）；</li>
 *   <li>候选点"离最近火更远"才求路（{@code getPathToXYZ(..., 8)}），**终点**再判一次更远才采纳。</li>
 * </ul>
 *
 * <p>适配登记：
 * <ul>
 *   <li>{@code isHarmedByFire()} → {@code !mob.fireImmune()}（端口把 R196 的各 {@code isHarmedByFire=false}
 *       统一落为 {@code EntityType.Builder.fireImmune()}，见 {@link MiteDamageImmunity}）；</li>
 *   <li>{@code aqz.aw.cF}（火方块 id 51）→ {@link Blocks#FIRE}；</li>
 *   <li>{@code getPathToXYZ} → {@code PathNavigation.createPath(BlockPos, max)}；{@code path.c()} → {@code getEndNode()}；</li>
 *   <li>{@code RNG.int_max}/{@code int_7_minus_3} → {@link MiteRngTables}（与 canonical 同一张表语义）；
 *       索引 {@code ++random_number_index & 32767} 逐次照抄；</li>
 *   <li><b>防御性差异（登记）</b>：canonical 在 {@code path.c()} 上不判空（0 节点路径会 NPE）；端口判 {@code end != null}
 *       —— 只影响不可能发生的空路径，不改变轨道。</li>
 * </ul>
 */
public final class MiteAvoidFireGoal extends MiteMovementGoal {
	/** canonical {@code :2} {@code max_path_length = 8}。 */
	private static final int MAX_PATH_LENGTH = 8;
	/** canonical {@code :3} {@code max_fires = 16}。 */
	private static final int MAX_FIRES = 16;

	private final int[] fireX = new int[MAX_FIRES];
	private final int[] fireY = new int[MAX_FIRES];
	private final int[] fireZ = new int[MAX_FIRES];
	private final double[] fireDistanceSq = new double[MAX_FIRES];
	private int numFires;

	public MiteAvoidFireGoal(PathfinderMob mob, float movementSpeed, boolean swimIfNecessary) {
		super(mob, movementSpeed, swimIfNecessary);
	}

	/**
	 * canonical {@code rp:8} / {@code sb:14}：{@code this.c.a(2, new EntityAIAvoidFire(this, 1.0F, true));}
	 * —— **priority 2**、速度 1.0F、允许游泳。
	 */
	public static void install(PathfinderMob mob) {
		mob.getGoalSelector().addGoal(2, new MiteAvoidFireGoal(mob, 1.0F, true));
	}

	/**
	 * canonical {@code a():21-27}：
	 * <pre>
	 * if (this.task_owner.ab.nextInt(10) > 0) return false;
	 * else return !this.task_owner.isHarmedByFire() ? false
	 *      : this.world.blockTypeIsNearTo(aqz.aw.cF, u, v, w, this.max_path_length, this.max_path_length / 4);
	 * </pre>
	 * 注意比较是 {@code > 0}（即 1/10 通过），且 {@code nextInt(10)} **无条件先抽**。
	 */
	@Override
	public boolean canUse() {
		if (this.mob.getRandom().nextInt(10) > 0) {
			return false;
		}

		if (this.mob.fireImmune()) {
			return false;
		}

		return MiteAiWorld.blockTypeIsNearTo(this.mob.level(), Blocks.FIRE,
				this.mob.getX(), this.mob.getY(), this.mob.getZ(),
				MAX_PATH_LENGTH, MAX_PATH_LENGTH / 4);
	}

	/** canonical {@code getDistanceSqToNearestFire:29-41}：对已收集的候选取最小（int 差值 + **float** 乘加）。 */
	private double getDistanceSqToNearestFire(int x, int y, int z) {
		double nearest = Double.MAX_VALUE;

		for (int i = 0; i < this.numFires; i++) {
			double distanceSq = MiteAiWorld.distSqFromDeltasFloat(x - this.fireX[i], y - this.fireY[i], z - this.fireZ[i]);

			if (distanceSq < nearest) {
				nearest = distanceSq;
			}
		}

		return nearest;
	}

	/**
	 * canonical {@code getMovementPath():43-98}。RNG 顺序：每轮候选 **3 次**（dx → dy → dz），最多 16 轮。
	 */
	@Override
	protected Path getMovementPath() {
		Level level = this.mob.level();

		this.numFires = MiteAiWorld.nearestBlockCandidates(level,
				this.mob.getX(), this.mob.getY() + this.mob.getBbHeight() * 0.75F, this.mob.getZ(),
				MAX_PATH_LENGTH * 2, MAX_PATH_LENGTH / 2, MAX_FIRES,
				new net.minecraft.world.level.block.Block[] { Blocks.FIRE },
				this.fireX, this.fireY, this.fireZ, this.fireDistanceSq);

		if (this.numFires == 0) {
			return null;
		}

		int x = net.minecraft.util.Mth.floor(this.mob.getX());
		int y = net.minecraft.util.Mth.floor(this.mob.getY());
		int z = net.minecraft.util.Mth.floor(this.mob.getZ());
		double longest = this.getDistanceSqToNearestFire(x, y, z);
		Path selectedPath = null;
		MiteRngTables rng = MiteRngTables.shared(level);

		for (int attempt = 0; attempt < 16; attempt++) {
			int dx = rng.intMax[++this.randomNumberIndex & 32767] % (MAX_PATH_LENGTH * 2 + 1) - MAX_PATH_LENGTH;
			int dy = rng.int7Minus3[++this.randomNumberIndex & 32767];
			int dz = rng.intMax[++this.randomNumberIndex & 32767] % (MAX_PATH_LENGTH * 2 + 1) - MAX_PATH_LENGTH;
			int trialX = x + dx;
			int trialY = y + dy;
			int trialZ = z + dz;

			for (int i = 0; i < 8 && MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY - 1, trialZ, false); i++) {
				trialY--;
			}

			for (int i = 0; i < 8 && !MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY, trialZ, false); i++) {
				trialY++;
			}

			double trialDistanceSq = this.getDistanceSqToNearestFire(trialX, trialY, trialZ);

			if (trialDistanceSq > longest) {
				Path path = this.mob.getNavigation().createPath(new BlockPos(trialX, trialY, trialZ), MAX_PATH_LENGTH);

				if (path != null) {
					Node end = path.getEndNode();

					if (end != null) {
						double endDistanceSq = this.getDistanceSqToNearestFire(end.x, end.y, end.z);

						if (endDistanceSq > longest) {
							longest = endDistanceSq;
							selectedPath = path;
						}
					}
				}
			}
		}

		return selectedPath;
	}
}
