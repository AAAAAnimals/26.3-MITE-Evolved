package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.pathfinder.Path;

/**
 * R196 {@code EntityAIFleeAttackerOrPanic}（{@code EntityAIFleeAttackerOrPanic.java:1-119}）
 * ——**逐行**端口，且继承 {@link MiteMovementGoal}（= canonical {@code EntityAIMovementTask}）。
 *
 * <pre>
 * :6-9    ctor(on task_owner, float movement_speed, float chance_of_panicking, boolean swim_if_necessary)
 * :11-13  getAttacker() = task_owner.getLastHarmingEntity()
 * :19-25  isPanicking(): if (task_owner.af() || task_owner.isSpooked()) startPanicking(); return panic_countdown > 0
 *         ——{@code nn.af():2155-2157} = {@code canCatchFire() && (fire > 0 || inLava())}（**着火**，不是"最近受伤"）
 * :27-35  a()  canUse: donePanicking 复位掷 1/10000；considerFleeing()；return has_decided_to_flee || isPanicking()
 * :37-40  getRandomPath() = rh.a(owner, 5, 4) → navigator.createPath(该点)
 * :42-56  getPathAwayFromAttacker(): findPathAwayFromXYZ(attacker, 16, 48, true)；成功则 fleeing = true + onFleeing()
 * :58-74  getMovementPath(): 恐慌 → 随机路径；否则先走近攻击者的反向路径，失败按 chance 抽恐慌再走随机路径
 * :76-87  c()  start: 恐慌抽签 → 若已不再恐慌则 donePanicking = true → super.c()
 * :89-101 e()  tick: 着火则 startPanicking()，否则倒计时归零置 donePanicking；
 *          **仅当**"刚进入恐慌 / 卡住 / 导航无路径"才重新 super.c()（重算路径 + moveTo）
 * :103-107 b() continue: considerStopFleeing()；return has_decided_to_flee || isPanicking()
 * :109-112 getMovementSpeed() = super.getMovementSpeed() + (isPanicking() ? 0.2F : 0.0F)
 * </pre>
 *
 * <p><b>fs-GRP-03</b>：{@code chance_of_panicking} 不再是常量 0.5，按物种落表（见 {@link #paramsFor}）；
 * 速度不再自造公式，而是 canonical 的 {@code movement_speed (+0.2F 恐慌)} 直接作 speedModifier。
 *
 * <p><b>fs-GRP-04</b>：恐慌抽签移回 {@code start()}（{@code tick()} 只负责倒计时与按需刷新路径）；
 * 逃逸路径改用 {@link MiteMovementGoal#findPathAwayFrom}（{@code abw:4763-4811}）。
 *
 * <p>{@code isSpooked()} 通过 {@link MiteSpooked}；{@code onFleeing()} 与
 * {@code fleeing=true} 对应 {@code mite$setFleeing(true)}。逃跑 tick 按 canonical 不调用
 * {@code super.tick()}，不推进基类的卡住计数和重算随机。
 *
 * <p><b>未游戏验证</b>。
 */
public final class MiteLivestockFleeGoal extends MiteMovementGoal {
	private final float chanceOfPanicking;
	private int panicCountdown;
	private boolean donePanicking;

	public MiteLivestockFleeGoal(PathfinderMob mob, float movementSpeed, float chanceOfPanicking,
			boolean swimIfNecessary) {
		super(mob, movementSpeed, swimIfNecessary);
		this.chanceOfPanicking = chanceOfPanicking;
	}

	/**
	 * canonical 各物种构造参数（{@code (movement_speed, chance_of_panicking, swim=true)}）。
	 *
	 * <pre>
	 * rq:20 鸡 1.3F / 0.75F   rr:15 牛 1.6F / 0.5F   rs:52 马 1.2F / 0.25F
	 * ry:26 猪 1.4F / 0.5F    rz:41 羊 1.4F / 0.5F   sf:37 狼 1.0F / 0.0F
	 * </pre>
	 */
	public static float[] paramsFor(EntityType<?> type) {
		if (type == EntityTypes.CHICKEN) {
			return new float[] {1.3F, 0.75F};
		}

		if (type == EntityTypes.COW || type == EntityTypes.MOOSHROOM) {
			return new float[] {1.6F, 0.5F};
		}

		if (type == EntityTypes.PIG || type == EntityTypes.SHEEP) {
			return new float[] {1.4F, 0.5F};
		}

		if (type == EntityTypes.HORSE) {
			return new float[] {1.2F, 0.25F};
		}

		if (type == EntityTypes.WOLF) {
			return new float[] {1.0F, 0.0F};
		}

		return new float[] {1.4F, 0.5F};
	}

	/** 一次性按物种装表（{@code priority} 由调用方给出，canonical 全部是 1）。 */
	public static void install(PathfinderMob mob, int priority) {
		if (mob.getGoalSelector().getAvailableGoals().stream().anyMatch(w -> w.getGoal() instanceof MiteLivestockFleeGoal)) return;
		float[] params = mob instanceof net.minecraft.world.entity.animal.equine.AbstractHorse ? new float[] {1.2F, 0.25F}
				: mob instanceof net.minecraft.world.entity.animal.wolf.Wolf ? new float[] {1.0F, 0.0F} : paramsFor(mob.getType());
		mob.getGoalSelector().addGoal(priority, new MiteLivestockFleeGoal(mob, params[0], params[1], true));
	}

	/** canonical {@code og.getLastHarmingEntity()}。 */
	private Entity getAttacker() {
		return mob instanceof MiteLastHarming holder ? holder.mite$getLastHarmingEntity() : null;
	}

	private MiteLivestock livestock() {
		return mob instanceof MiteLivestock livestock ? livestock : null;
	}

	private boolean isSpooked() {
		return mob instanceof MiteSpooked spooked && spooked.mite$isSpooked();
	}

	/** canonical {@code nn.af():2155-2157}：{@code canCatchFire() && (fire > 0 || inLava())}。 */
	private boolean isBurning() {
		return mob.isOnFire() || (mob.isInLava() && !mob.fireImmune());
	}

	/** canonical {@code :19-25}。 */
	private boolean isPanicking() {
		if (isBurning() || isSpooked()) {
			startPanicking();
		}

		return this.panicCountdown > 0;
	}

	/** canonical {@code :15-17}：{@code ab.nextInt(100) + 100}。 */
	private void startPanicking() {
		this.panicCountdown = mob.getRandom().nextInt(100) + 100;
	}

	/** canonical {@code :27-35}。 */
	@Override
	public boolean canUse() {
		// canonical `EntityAIFleeAttackerOrPanic:29`：`this.world.s.nextInt(10000) == 0`
		// —— 世界随机源（`abw.s`），不是实体随机源；端口原先用 `mob.getRandom()` 属错误随机流。
		if (this.donePanicking && mob.level().getRandom().nextInt(10000) == 0) {
			this.donePanicking = false;
		}

		MiteLivestock livestock = livestock();

		if (livestock != null) {
			livestock.mite$considerFleeing();
		}

		return (livestock != null && livestock.mite$hasDecidedToFlee()) || isPanicking();
	}

	/** canonical {@code :103-107}。 */
	@Override
	public boolean canContinueToUse() {
		MiteLivestock livestock = livestock();

		if (livestock != null) {
			livestock.mite$considerStopFleeing();
		}

		return (livestock != null && livestock.mite$hasDecidedToFlee()) || isPanicking();
	}

	/** canonical {@code :76-87}。 */
	@Override
	public void start() {
		if (!this.donePanicking && mob.getRandom().nextFloat() < this.chanceOfPanicking) {
			startPanicking();
		}

		if (!isPanicking()) {
			this.donePanicking = true;
		}

		super.start();
	}

	/** canonical {@code :89-101}。 */
	@Override
	public void tick() {
		// canonical `EntityAIFleeAttackerOrPanic.e():90-101` **不调用** 父任务 `EntityAIMovementTask.e()`，
		// 因此父级的「未移动计数」在本任务推进期间不递增、也不会多抽父级 tick 里的随机 —— 端口原先
		// 先 `super.tick()` 会多跑一轮父 tick（F-0945）。

		int panicCountdownBefore = this.panicCountdown;

		if (isBurning()) {
			startPanicking();
		} else if (this.panicCountdown > 0 && --this.panicCountdown == 0) {
			this.donePanicking = true;
		}

		if ((panicCountdownBefore == 0 && this.panicCountdown > 0) || taskOwnerIsStuck()
				|| mob.getNavigation().isDone()) {
			super.start(); // canonical `super.c()`：重算路径并 moveTo
		}
	}

	@Override
	public void stop() {
		// canonical `EntityAIFleeAttackerOrPanic.d():114-118`：先 `task_owner.considerStopFleeing()`，
		// 再 `super.d()`。considerStopFleeing 只在「无攻击者」或「攻击者 >40 格」时清
		// `has_decided_to_flee`/`fleeing`；否则保留 —— 端口原先无条件 `mite$setFleeing(false)`（F-0944）。
		MiteLivestock livestock = livestock();

		if (livestock != null) {
			livestock.mite$considerStopFleeing();
		}

		super.stop();
	}

	/** canonical {@code :109-112}。 */
	@Override
	protected double getMovementSpeed() {
		return (float) super.getMovementSpeed() + (isPanicking() ? 0.2F : 0.0F);
	}

	/** canonical {@code :58-74}。 */
	@Override
	protected Path getMovementPath() {
		if (isPanicking()) {
			return getRandomPath();
		}

		Path away = getPathAwayFromAttacker();

		if (away == null) {
			if (mob.getRandom().nextFloat() < this.chanceOfPanicking) {
				startPanicking();
			}

			return getRandomPath();
		}

		return away;
	}

	/** canonical {@code :42-56}。 */
	private Path getPathAwayFromAttacker() {
		Entity attacker = getAttacker();

		if (attacker == null) {
			return null;
		}

		Path path = findPathAwayFrom(Mth.floor(attacker.getX()), Mth.floor(attacker.getY()),
				Mth.floor(attacker.getZ()), 16, 48);

		if (path == null) {
			return null;
		}

		MiteLivestock livestock = livestock();

		if (livestock != null) {
			livestock.mite$setFleeing(true);
		}
		if (mob instanceof MiteWitchAlly ally) {
			ally.mite$onFleeing();
		}

		return path;
	}

	/** EntityAIFleeAttackerOrPanic:37-40 -> rh:24-79, undirected non-intensive 5/4 search. */
	private Path getRandomPath() {
		int originX = Mth.floor(mob.getX()), originY = Mth.floor(mob.getY()), originZ = Mth.floor(mob.getZ());
		BlockPos home = mob.getHomePosition();
		float dx = home.getX() - originX, dy = home.getY() - originY, dz = home.getZ() - originZ;
		double expandedRadius = (float) mob.getHomeRadius() + 5;
		boolean restrict = mob.hasHome() && dx * dx + dy * dy + dz * dz + 4.0F < expandedRadius * expandedRadius;
		float bestWeight = -100.0F;
		BlockPos best = null;
		for (int attempt = 0; attempt < 10; attempt++) {
			int x = originX + mob.getRandom().nextInt(11) - 5;
			int y = originY + mob.getRandom().nextInt(9) - 4;
			int z = originZ + mob.getRandom().nextInt(11) - 5;
			BlockPos candidate = new BlockPos(x, y, z);
			dx = home.getX() - x; dy = home.getY() - y; dz = home.getZ() - z;
			float radius = mob.getHomeRadius();
			if (restrict && !(dx * dx + dy * dy + dz * dz < radius * radius)) continue;
			float weight = mob.getWalkTargetValue(candidate);
			if (weight > bestWeight) { bestWeight = weight; best = candidate; }
		}
		return best == null ? null : mob.getNavigation().createPath(best, 0);
	}
}
