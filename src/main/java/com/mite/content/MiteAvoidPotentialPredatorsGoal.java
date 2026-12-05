package com.mite.content;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

/**
 * R196 {@code EntityAIAvoidPotentialPredators}（{@code EntityAIAvoidPotentialPredators.java:1-120}）。
 *
 * <p>{@code a()}（canUse）：{@code nextInt(10)>0} → false（仅 1/10 概率评估）；取 (±32,±4,±32) 盒内
 * {@code getPredatorsWithinAABBForEntity} 的捕食者，最近捕食者距离² 需 &lt; {@code 32²/4=256}。
 * {@code getMovementPath()}：16 次 {@code int_max%domain-32}/{@code int_7_minus_3} 采样并落到可站位，
 * 取「离最近捕食者更远」且可寻路者。{@code getMovementSpeed()}：捕食者正锁定自己时 ×1.2。
 *
 * <p><b>登记（适配）</b>：马 {@code isShy} 追加玩家猎物未接（家畜非马；村民也走不到该分支）；捕食者集合见
 * {@link MitePredation}（其中 {@code preysUpon} 已含「蠹虫/夜翼 → 村民」分支，故村民作猎物成立）。
 */
public final class MiteAvoidPotentialPredatorsGoal extends MiteMovementGoal {
	private static final int MAX_PATH_LENGTH = 32;
	/**
	 * canonical 只要求 {@code og}（{@code EntityAIMovementTask} 的 task_owner，即任意 PathfinderMob）：
	 * 构造签名 {@code EntityAIAvoidPotentialPredators(og task_owner, float movement_speed, boolean
	 * swim_if_necessary)}（{@code EntityAIAvoidPotentialPredators.java:9-11}）；对 {@code Animal} 的唯一依赖是
	 * **马的 shy 分支** {@code if (this.task_owner instanceof rs)}（{@code :29-35}），属可选分支。
	 * 故此处用 {@link PathfinderMob}（村民也要注册：{@code ub.java:48}），非 Animal 也能安全运行。
	 */
	private final PathfinderMob self;
	private double distanceSqToNearestPredator;
	private List<LivingEntity> predators;

	public MiteAvoidPotentialPredatorsGoal(PathfinderMob mob) {
		// 既有登记方（家畜/马）使用 canonical 的 1.0F。
		this(mob, 1.0F);
	}

	/**
	 * canonical 移动速度是构造参数；村民登记为 {@code 0.6F}
	 * （{@code ub.java:48 c.a(2, new EntityAIAvoidPotentialPredators(this, 0.6F, true))}）。
	 */
	public MiteAvoidPotentialPredatorsGoal(PathfinderMob mob, float movementSpeed) {
		super(mob, movementSpeed, true);
		this.self = mob;
	}

	@Override
	public boolean canUse() {
		if (self.getRandom().nextInt(10) > 0) {
			return false;
		}

		AABB box = new AABB(self.getX()-MAX_PATH_LENGTH,self.getY()-4.0,self.getZ()-MAX_PATH_LENGTH,
				self.getX()+MAX_PATH_LENGTH,self.getY()+4.0,self.getZ()+MAX_PATH_LENGTH);
		this.predators = MitePredation.getPredatorsWithin(self, box);
		// EntityAIAvoidPotentialPredators:29-35 + rs.isShy:973-975 (adult, untamed, temper <= 0): add players.
		if (self instanceof net.minecraft.world.entity.animal.equine.AbstractHorse horse
				&& !horse.isBaby() && !horse.isTamed() && horse.getTemper() <= 0) {
			this.predators = new java.util.ArrayList<>(this.predators);
			this.predators.addAll(self.level().getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, box));
		}
		this.distanceSqToNearestPredator = distanceSqToNearestPredator(
				Mth.floor(self.getX()), Mth.floor(self.getY()), Mth.floor(self.getZ()));
		return this.distanceSqToNearestPredator < (double) MAX_PATH_LENGTH * MAX_PATH_LENGTH / 4.0;
	}

	@Override
	protected Path getMovementPath() {
		Level level = self.level();
		MiteRngTables rng = MiteRngTables.shared(level);
		int preyX = Mth.floor(self.getX());
		int preyY = Mth.floor(self.getY());
		int preyZ = Mth.floor(self.getZ());
		double longestDistanceSq = this.distanceSqToNearestPredator;
		Path selected = null;
		int domainSize = MAX_PATH_LENGTH * 2 + 1;

		for (int attempt = 0; attempt < 16; attempt++) {
			int dx = rng.intMax[++this.randomNumberIndex & 32767] % domainSize - MAX_PATH_LENGTH;
			int dy = rng.int7Minus3[++this.randomNumberIndex & 32767];
			int dz = rng.intMax[++this.randomNumberIndex & 32767] % domainSize - MAX_PATH_LENGTH;
			int trialX = preyX + dx;
			int trialY = preyY + dy;
			int trialZ = preyZ + dz;

			for (int i = 0; i < 8 && MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY - 1, trialZ, false); i++) {
				trialY--;
			}
			for (int i = 0; i < 8 && !MiteAiWorld.isAirOrPassableBlock(level, trialX, trialY, trialZ, false); i++) {
				trialY++;
			}

			double trialDistanceSq = distanceSqToNearestPredator(trialX, trialY, trialZ);
			if (trialDistanceSq > longestDistanceSq) {
				Path path = self.getNavigation().createPath(new BlockPos(trialX, trialY, trialZ), MAX_PATH_LENGTH);
				if (path != null) {
					Node end = path.getEndNode();
					if (end != null) {
						double endDistanceSq = distanceSqToNearestPredator(end.x, end.y, end.z);
						if (endDistanceSq > longestDistanceSq) {
							longestDistanceSq = endDistanceSq;
							selected = path;
						}
					}
				}
			}
		}

		return selected;
	}

	/** R196 {@code getDistanceSqToNearestPredator:43-54}（坐标差为 double）。 */
	private double distanceSqToNearestPredator(int x, int y, int z) {
		double best = Double.MAX_VALUE;
		if (this.predators == null) {
			return best;
		}
		for (LivingEntity predator : this.predators) {
			double distanceSq = MiteAiWorld.distSq(x - predator.getX(), y - predator.getY(), z - predator.getZ());
			if (distanceSq < best) {
				best = distanceSq;
			}
		}
		return best;
	}

	/** R196 {@code isPredatorAttacking:100-108}. */
	private boolean isPredatorAttacking() {
		if (this.predators == null) {
			return false;
		}
		for (LivingEntity predator : this.predators) {
			if (predator instanceof Mob mob && mob.getTarget() == self) {
				return true;
			}
		}
		return false;
	}

	/** R196 {@code getMovementSpeed:110-113}：捕食者锁定自己时 ×1.2。 */
	@Override
	protected double getMovementSpeed() {
		return super.getMovementSpeed() * (isPredatorAttacking() ? 1.2F : 1.0F);
	}

	@Override
	public void stop() {
		super.stop();
		this.predators = null;
	}
}
