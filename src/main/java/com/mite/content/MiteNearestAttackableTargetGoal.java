package com.mite.content;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** R196 qy:19-36,76-88,107-131: unscaled scan chance, bounded vertical search and retargeting. */
public class MiteNearestAttackableTargetGoal<T extends LivingEntity> extends NearestAttackableTargetGoal<T> {
	private final int chance;
	private final boolean mustSee;
	private final boolean mustReach;
	private int reachCache;
	private int reachCacheChecks;
	private int watcherUnseenChecks;

	public MiteNearestAttackableTargetGoal(Mob mob, Class<T> type, int chance, boolean mustSee,
			boolean mustReach, TargetingConditions.Selector selector) {
		super(mob, type, 0, mustSee && !isAnimalWatcher(mob), mustReach, selector);
		this.chance = chance;
		this.mustSee = mustSee;
		this.mustReach = mustReach;
	}

	@Override
	public boolean canUse() {
		// qy:96-105 —— 外部 setTarget 留下的 AI_retarget 优先；此分支跳过 qy:107-109 的 nextInt(b) 抽签（RNG 顺序红线）。
		LivingEntity hinted = MiteAIRetarget.poll(this.mob);
		if (hinted != null) {
			this.target = hinted;
			return true;
		}
		if (this.chance > 0 && this.mob.getRandom().nextInt(this.chance) != 0) return false;
		return super.canUse();
	}

	@Override
	protected AABB getTargetSearchArea(double distance) {
		boolean zombieAnimal = this.scansAnimalsAsTw();
		return this.mob.getBoundingBox().inflate(zombieAnimal ? distance / 2.0 : distance,
				zombieAnimal ? 3.0 : 6.0, zombieAnimal ? distance / 2.0 : distance);
	}

	private boolean scansAnimalsAsTw() {
		// qy:31 checks tw, not EntityAnimalWatcher or the host inheritance tree.
		return this.targetType == Animal.class && this.mob instanceof Zombie
				&& !(this.mob instanceof MiteGhoul) && !(this.mob instanceof MiteWight);
	}

	/** R196 qy:29 and re:35 use the full range; on.bl:36-40 caps only the legacy AI. */
	@Override
	protected double getFollowDistance() {
		return W07R196GoalSupport.maxTargettingRange(this.mob);
	}

	@Override
	protected void findTarget() {
		var level = getServerLevel(this.mob);
		boolean mayDig = this.mayDig();
		boolean scansAnimals = this.targetType == Animal.class;
		boolean zombieAnimal = this.scansAnimalsAsTw();
		// qy/qz/re use the inflated query box, not a second spherical range test for animals.
		var baseConditions = this.targetConditions.range(scansAnimals ? -1.0 : this.getFollowDistance());
		// R196 re:102,144-154: waive sight only while the watcher can currently dig.
		var conditions = !this.mustSee || mayDig ? baseConditions.copy().ignoreLineOfSight() : baseConditions;
		// 2026-11-11 OPT-17: hand loop with strict < keeps stream().min's first-wins tie order.
		LivingEntity nearest = null;
		double nearestDist = 0.0;
		for (LivingEntity candidate : this.mob.level().getEntitiesOfClass(this.targetType,
				this.getTargetSearchArea(this.getFollowDistance()), entity ->
						conditions.test(level, this.mob, entity)
						&& (!this.mustReach || this.isR196Reachable(entity)))) {
			double d = this.mob.distanceToSqr(candidate);
			// qy:85-87 applies special prey exclusions after candidate qualification.
			if ((scansAnimals && candidate instanceof MiteHellhound)
					|| (zombieAnimal && candidate instanceof Wolf && d > 64.0)) continue;
			if (nearest == null || d < nearestDist) {
				nearest = candidate;
				nearestDist = d;
			}
		}
		this.target = nearest;
		// qy:56-72: bow skeletons may additionally acquire players up to twenty blocks above.
		// qy:38-55: an AnimalWatcher that may dig and stands outdoors may acquire players 6..14
		// blocks above within a four-block horizontal radius (no line-of-sight test).
		if (this.target == null && this.targetType == Player.class) {
			if (isAnimalWatcher(this.mob)) {
				if (mayDig && MiteOutdoors.isOutdoors(level, this.mob.blockPosition())) {
					this.target = level.players().stream().filter(player -> {
						double dy = player.getY() - this.mob.getY();
						double dx = player.getX() - this.mob.getX(), dz = player.getZ() - this.mob.getZ();
						return dy >= 6.0 && dy <= 14.0 && dx * dx + dz * dz < 16.0
								&& !player.isSpectator() && !player.getAbilities().invulnerable;
					}).min(java.util.Comparator.comparingDouble(this.mob::distanceToSqr)).orElse(null);
				}
			} else if (this.mob instanceof net.minecraft.world.entity.monster.skeleton.AbstractSkeleton
					&& this.mob.getMainHandItem().getItem() instanceof net.minecraft.world.item.BowItem) {
				this.target = level.players().stream().filter(player -> {
					double dy = player.getY() - this.mob.getY();
					double dx = player.getX() - this.mob.getX(), dz = player.getZ() - this.mob.getZ();
					return dy >= 6.0 && dy <= 20.0 && dx * dx + dz * dz < this.getFollowDistance() * this.getFollowDistance()
							&& !player.isSpectator() && !player.getAbilities().invulnerable
							&& this.mob.getSensing().hasLineOfSight(player);
				}).min(java.util.Comparator.comparingDouble(this.mob::distanceToSqr)).orElse(null);
			}
		}
		this.target = attackableMountOrSelf(this.target);
	}

	/**
	 * canonical {@code EntityAnimalWatcher} 的实例集合：{@code tw}（含 {@code tn}(PigZombie)、
	 * {@code EntityRevenant}、僵尸村民状态）、{@code EntityGhoul}、{@code EntityEarthElemental}。
	 * 端口映射：host {@code Zombie} 族（{@code MiteGhoul}/{@code MiteRevenant} 均 {@code extends Zombie}；
	 * {@code ZombieAdultStateMixin:32-36} 已确认 {@code ZombieVillager}/{@code ZombifiedPiglin} 同属 {@code tw}）
	 * ＋ {@code MiteEarthElemental}（canonical {@code EntityEarthElemental extends EntityAnimalWatcher}）。
	 * <b>必须排除</b> {@code MiteWight}：canonical {@code EntityWight extends tm}，**不是** AnimalWatcher，
	 * 而端口为复用僵尸行为把它做成 {@code extends Zombie}。{@code MiteInvisibleStalker} 继承 {@code Enderman}，
	 * 天然排除（canonical {@code EntityInvisibleStalker extends tm}）。
	 */
	private static boolean isAnimalWatcher(Mob mob) {
		if (mob instanceof MiteEarthElemental) return true;
		return mob instanceof Zombie && !(mob instanceof MiteWight);
	}

	private boolean mayDig() {
		return isAnimalWatcher(this.mob) && this.mob instanceof MiteDigger digger && digger.mite$isDiggingEnabled();
	}

	@Override
	public boolean canContinueToUse() {
		if (!super.canContinueToUse()) return false;
		// R196 re:25-49: pause the sight counter while the watcher can dig.
		if (this.mustSee && isAnimalWatcher(this.mob) && !this.mayDig()) {
			if (this.mob.getSensing().hasLineOfSight(this.mob.getTarget())) {
				this.watcherUnseenChecks = 0;
			} else if (++this.watcherUnseenChecks > reducedTickDelay(this.unseenMemoryTicks)) {
				return false;
			}
		}
		return true;
	}

	private static LivingEntity attackableMountOrSelf(LivingEntity target) {
		// qy:144-145 checks nn.h only, not modern temporary invulnerability.
		return target != null && target.getVehicle() instanceof LivingEntity mount && !mount.isPermanentlyInvulnerable()
				? mount : target;
	}

	/** re:98-141: the cache is shared across candidates and expires by checks, not by ticks. */
	private boolean isR196Reachable(LivingEntity candidate) {
		if (!this.mob.isWithinHome(candidate.blockPosition())) return false;
		if (--this.reachCacheChecks <= 0) this.reachCache = 0;
		if (this.reachCache == 0) {
			this.reachCacheChecks = 10 + this.mob.getRandom().nextInt(5);
			var path = this.mob.getNavigation().createPath(candidate, 0);
			var end = path == null ? null : path.getEndNode();
			if (end == null) {
				this.reachCache = 2;
			} else {
				int dx = end.x - candidate.getBlockX();
				int dz = end.z - candidate.getBlockZ();
				this.reachCache = dx * dx + dz * dz <= 2.25 ? 1 : 2;
			}
		}
		return this.reachCache == 1;
	}

	@Override
	public void start() {
		this.reachCache = 0;
		this.reachCacheChecks = 0;
		this.watcherUnseenChecks = 0;
		// qy:136-138：坐骑本体可攻击时先换成坐骑。
		this.target = attackableMountOrSelf(this.target);
		// qy:140 `this.c.d(this.g)` 是目标 AI 的**内部**写入（不是外部 setTarget），canonical 不回流 AI_retarget。
		MiteAIRetarget.beginAiAssignment(this.mob);
		try {
			if (this.target != null) this.mob.setTarget(this.target);
			super.start();
		} finally {
			MiteAIRetarget.endAiAssignment(this.mob);
		}
	}

	@Override
	public boolean requiresUpdateEveryTick() { return true; }

	@Override
	public void tick() {
		if (this.mob.getRandom().nextInt(40) == 0) {
			LivingEntity previous = this.target;
			this.findTarget();
			if (this.target != null && this.target != previous && this.mob.getSensing().hasLineOfSight(this.target)) {
				super.stop();
				this.start();
				return;
			}
			this.target = previous;
		}
		this.target = attackableMountOrSelf(this.target);
		super.tick();
	}
}
