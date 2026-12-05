package com.mite.content;

import java.util.EnumSet;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * AI-A01..A15（2026-11-11）：R196 蛛形纲（{@code EntityArachnid extends tm extends on}）旧 AI 整链端口。
 *
 * <p>R196 {@code of.java:2077-2087}：{@code bf() ? bi() : bl()}；{@code og.bf():677} = false 且蛛形纲不覆写 ⇒
 * 每 tick 只跑 {@code on.bl():28-254}，<b>不跑任何 EntityAITask</b>。故挂载点
 * （{@code R196SpiderPeaceMixin#mite$installLegacyAi}）清空现代 goal/target 选择器，本 goal 以 {@code canUse()=true}
 * 每 tick 执行一次 {@code on.bl} 体：
 * <ul>
 *   <li>flee {@code on.bl:42-56}（{@code of.considerFleeing:2487-2496} / {@code considerStopFleeing:2498-2512}，
 *       受击时 {@code of.attackEntityFrom:830-833} 触发，见 {@link #onHurt}）；</li>
 *   <li>目标 {@code on.bl:63-126}：%10 {@code findPlayerToAttack}（{@code EntityArachnid:144-146} 白天门 +
 *       {@code abw.getClosestVulnerablePlayer:4945-4982}，{@code requiresLineOfSightToTargets()=false :252-255}），
 *       否则 {@code nextFloat()<0.01F} {@code findNonPlayerToAttack}（{@code EntityArachnid:149-153} 鸡 AABB(d,d/4,d)
 *       + {@code abw.findNearestSeenEntityWithinAABB:4548-4565}）；</li>
 *   <li>攻击 {@code EntityArachnid.a(nn,float):164-181} 扑击 (2,6) 1/10 → 否则 {@code tm.a:173-182}
 *       （{@code aC<=0 && dist<1.75F && 垂直重叠} → aC=20）；</li>
 *   <li>重路 %8/%40、{@code nextInt(150)} 游走 {@code on.bK:256-299}、仙人掌窗不承载（蛛形纲无仙人掌打点承载，登记）；</li>
 *   <li>跟路 {@code on.bl:157}：{@code nextInt(fleeing?1000:100)>0}；{@code :221-226} 攀爬者朝向目标 30/30 + 树叶跳；
 *       {@code :232} {@code nextFloat()<0.8F && (inWater||inLava)} 跳；else {@code :238-252} 重找目标或清路。</li>
 * </ul>
 * <p>目标真源 = 现代 {@code getTarget()}（{@code on.j}），以便 {@code R196SpiderPeaceMixin} 的
 * {@code checkSwitchingToPeaceful}、吐网、相位蛛瞬移读到同一值。
 * <p>登记（适配近似）：逐节点推进交由现代 navigation；{@code q.a(...,max_path_length,...)} 的单次路径长度上限
 * 无对应参数；扑击路径 {@code q.a(this,target,8.0F,...)} 以 {@code createPath(target,1)} 承接。
 */
public class MiteArachnidLegacyAiGoal extends Goal {
	private final Spider mob;
	/** canonical {@code on.bp}。 */
	private Path path;
	/** canonical {@code of.aC}（tm.a 近战冷却）。 */
	private int attackCooldown;
	/** canonical {@code of.fleeing} / {@code of.has_decided_to_flee}。 */
	private boolean fleeing;
	private boolean hasDecidedToFlee;
	/** canonical {@code of.getLastHarmingEntity()}（of:832 写入）。 */
	private Entity lastHarmingEntity;

	public MiteArachnidLegacyAiGoal(Spider mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP, Flag.TARGET));
	}

	@Override public boolean canUse() { return !this.mob.level().isClientSide(); }
	@Override public boolean canContinueToUse() { return this.canUse(); }
	@Override public boolean requiresUpdateEveryTick() { return true; }
	@Override public void tick() { this.bl(); }

	/** EntityPhaseSpider.c():41 读 {@code this.fleeing}。 */
	public boolean isFleeing() { return this.fleeing; }

	// ---------------------------------------------------------------------------------------------
	// 受击（of.attackEntityFrom:824-833 → considerFleeing；tm.attackEntityFrom:23-37 → j = responsible）
	// ---------------------------------------------------------------------------------------------

	public void onHurt(Entity responsible) {
		if (responsible == null || !this.mob.isAlive()) {
			return; // tm:25 entityWasDestroyed ⇒ 不设目标
		}
		if (responsible instanceof LivingEntity) {
			this.lastHarmingEntity = responsible; // of:832
			this.considerFleeing();               // of:833
		}
		// tm:28-29：this.n != var3 && this.o != var3 && var3 != this ⇒ j = var3（n=骑乘者、o=坐骑）。
		if (responsible != this.mob && !this.mob.hasPassenger(responsible) && this.mob.getVehicle() != responsible
				&& responsible instanceof LivingEntity living) {
			this.setTarget(living);
		}
	}

	private boolean isBadlyWounded() { // of:2479-2481
		return this.mob.getHealth() / this.mob.getMaxHealth() < 0.2F;
	}

	private void considerFleeing() { // of:2487-2496（fleesWhenBadlyWounded:2483 恒 true；aM()=亡灵）
		Entity e = this.lastHarmingEntity;
		if (e != null && !this.mob.isInvertedHealAndHarm() && this.isBadlyWounded() && !(this.mob.distanceTo(e) > 32.0F)) {
			this.hasDecidedToFlee = this.mob.getRandom().nextInt(2) == 0;
		} else {
			this.hasDecidedToFlee = false;
		}
	}

	private boolean considerStopFleeing() { // of:2498-2512
		Entity e = this.lastHarmingEntity;
		if (e != null && e.isAlive() && this.isBadlyWounded()) {
			if (this.mob.distanceTo(e) > 40.0F) {
				this.fleeing = false;
				return true;
			}
			return false;
		}
		this.hasDecidedToFlee = false;
		this.fleeing = false;
		return true;
	}

	// ---------------------------------------------------------------------------------------------
	// on.bl():28-254
	// ---------------------------------------------------------------------------------------------

	private void bl() {
		// of.l_():210-213 aC 递减（AI 之前）。
		if (this.attackCooldown > 0) {
			this.attackCooldown--;
		}
		final float var21 = this.targettingRange(); // on:36-40
		final int ticks = this.mob.tickCount + this.mob.getId() * 47; // on:58

		// on:42-56 flee
		if (this.fleeing) {
			if (this.path == null || this.considerStopFleeing()) {
				this.fleeing = false;
				this.path = null;
			}
		} else if (this.hasDecidedToFlee && !this.considerStopFleeing()) {
			Entity a = this.lastHarmingEntity;
			Path away = this.findPathAwayFrom(Mth.floor(a.getX()), Mth.floor(a.getY()), Mth.floor(a.getZ()), 16, 48);
			if (away != null) {
				this.fleeing = true;
				this.setTarget(null);
				this.path = away;
				this.mob.getNavigation().moveTo(away, 1.0D); // of.onFleeing():2514 空实现
			}
		}

		LivingEntity j = this.mob.getTarget();
		if (!this.fleeing) {
			if (j != null && (j.isRemoved() || j.getHealth() <= 0.0F)) { // on:64-66
				this.setTarget(null);
				j = null;
			}
			if (j == null) {
				if (ticks % 10 == 0) { // on:69-71
					j = this.findPlayerToAttack(var21);
					this.setTarget(j);
				}
				if (j != null) { // on:73-74
					this.path = this.mob.getNavigation().createPath(j, 1);
				} else if (this.mob.getRandom().nextFloat() < 0.01F) { // on:75-77
					j = this.findNonPlayerToAttack(var21);
					this.setTarget(j);
				}
			} else if (j.isAlive()) { // on:110-122
				float dist = j.distanceTo(this.mob);
				if (MiteAiWorld.hasLineOfStrike(this.mob, j)) {
					this.attack(j, dist);
				}
			} else { // on:123-125
				this.setTarget(null);
				j = null;
			}
		}
		j = this.mob.getTarget();

		// on:129-151
		if (j != null && ticks % 8 == 0) {
			Path refreshed = this.mob.getNavigation().createPath(j, 1); // on:130-142（max_path_length 无对应，登记）
			if (refreshed != null) {
				this.path = refreshed;
			}
		} else if (!this.fleeing && this.path == null && j == null && this.mob.getRandom().nextInt(150) == 0) {
			this.bK(); // on:143-144
		}

		// on:153-253
		boolean inWater = this.mob.isInWater();
		boolean inLava = this.mob.isInLava();
		if (this.path != null && this.mob.getRandom().nextInt(this.fleeing ? 1000 : 100) > 0 && !this.path.isDone()) {
			this.mob.getNavigation().moveTo(this.path, 1.0D);
			j = this.mob.getTarget();
			// on:221-226：EntityArachnid.canClimbWalls():15-17 恒 true ⇒ faceEntity(j,30,30) + 树叶中目标在上 ⇒ 跳。
			if (j != null) {
				this.mob.getLookControl().setLookAt(j, 30.0F, 30.0F);
				if (this.mob.level().getBlockState(this.mob.blockPosition()).is(BlockTags.LEAVES)
						&& j.getBoundingBox().minY > this.mob.getBoundingBox().minY) {
					this.mob.getJumpControl().jump();
				}
			}
			// on:232-234
			if (this.mob.getRandom().nextFloat() < 0.8F && (inWater || inLava)) {
				this.mob.getJumpControl().jump();
			}
		} else {
			if (this.path != null) { // on:238-249
				j = this.findPlayerToAttack(var21);
				if (j == null) {
					j = this.findNonPlayerToAttack(var21);
				}
				this.setTarget(j);
				if (j != null) {
					this.path = this.mob.getNavigation().createPath(j, 1);
					return;
				}
			}
			this.path = null; // on:251-252
		}
	}

	/** {@code on.bl:36-40} + {@code og.getMaxTargettingRange:1276-1290} + {@code EntityWoodSpider.getMaxTargettingRange:52-55}（子类继承 ⇒ instanceof）。 */
	private float targettingRange() {
		float range = W07R196GoalSupport.maxTargettingRange(this.mob);
		if (this.mob instanceof MiteWoodSpider && !(W07R196Light.entityBrightness(this.mob) < 0.65F)) {
			range *= 0.5F;
		}
		return Math.min(range, 24.0F);
	}

	private void setTarget(LivingEntity target) {
		if (this.mob.getTarget() == target) {
			return;
		}
		MiteAIRetarget.beginAiAssignment(this.mob);
		try {
			this.mob.setTarget(target);
		} finally {
			MiteAIRetarget.endAiAssignment(this.mob);
		}
	}

	// ---------------------------------------------------------------------------------------------
	// 攻击：EntityArachnid.a(nn,float):164-181 → tm.a:173-182
	// ---------------------------------------------------------------------------------------------

	private void attack(LivingEntity target, float dist) {
		// EntityArachnid:166（canJump():160-162 恒 true；nextInt(10) 仅在 (2,6) 内才抽）
		if (dist > 2.0F && dist < 6.0F && this.mob.getRandom().nextInt(10) == 0) {
			if (this.mob.onGround()) { // :168-180
				double dx = target.getX() - this.mob.getX();
				double dz = target.getZ() - this.mob.getZ();
				float h = (float) Math.sqrt(dx * dx + dz * dz);
				Vec3 m = this.mob.getDeltaMovement();
				this.mob.setDeltaMovement(dx / h * 0.5 * 0.8F + m.x * 0.2F, 0.4F, dz / h * 0.5 * 0.8F + m.z * 0.2F);
				float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI - 90.0);
				if (yaw < 0.0F) yaw += 360.0F;
				this.mob.setYRot(yaw);
				Path p = this.mob.getNavigation().createPath(target, 1); // q.a(this,target,8.0F,...)
				if (p != null) {
					this.path = p;
					this.mob.getNavigation().moveTo(p, 1.0D);
				}
			}
			return;
		}
		// tm.a:173-182
		if (this.attackCooldown <= 0 && dist < 1.75F
				&& target.getBoundingBox().maxY > this.mob.getBoundingBox().minY
				&& target.getBoundingBox().minY < this.mob.getBoundingBox().maxY) {
			this.attackCooldown = 20;
			if (this.mob.level() instanceof ServerLevel server) {
				this.mob.doHurtTarget(server, target);
			}
		}
	}

	// ---------------------------------------------------------------------------------------------
	// 目标查找
	// ---------------------------------------------------------------------------------------------

	/** EntityArachnid.peacefulDuringDay():139-141（WoodSpider:25 / DemonSpider:30 / te:13 = false）。 */
	private boolean peacefulNow() {
		boolean peacefulDuringDay = !(this.mob instanceof MiteWoodSpider) && !(this.mob instanceof MiteDemonSpider)
				&& !(this.mob instanceof CaveSpider);
		return peacefulDuringDay && W07R196Light.entityBrightness(this.mob) > 0.5F
				&& MiteOutdoors.isOutdoors(this.mob.level(), this.mob.blockPosition());
	}

	/** EntityArachnid.findPlayerToAttack:144-146 → og:1539-1545 → abw.getClosestVulnerablePlayer:4945-4982（LOS=false）。 */
	private LivingEntity findPlayerToAttack(float max) {
		if (this.peacefulNow() || !(this.mob.level() instanceof ServerLevel server)) {
			return null;
		}
		TargetingConditions conditions = TargetingConditions.forCombat().ignoreLineOfSight().range(max);
		double cy = this.mob.getY() + this.mob.getBbHeight() / 2.0F; // abw:4947
		LivingEntity closest = null;
		double best = -1.0;
		for (Player player : server.players()) {
			if (!conditions.test(server, this.mob, player)) continue;
			double d = player.distanceToSqr(this.mob.getX(), cy, this.mob.getZ());
			if (best == -1.0 || d < best) { // abw:4974 严格 <
				best = d;
				closest = player;
			}
		}
		return closest;
	}

	/** EntityArachnid.findNonPlayerToAttack:149-153 + abw.findNearestSeenEntityWithinAABB:4548-4565。 */
	private LivingEntity findNonPlayerToAttack(float max) {
		if (this.peacefulNow()) {
			return null;
		}
		List<Chicken> list = this.mob.level().getEntitiesOfClass(Chicken.class,
				this.mob.getBoundingBox().inflate(max, max / 4.0F, max));
		LivingEntity closest = null;
		double best = Double.MAX_VALUE;
		for (Chicken c : list) {
			if (c.isRemoved() || c.getHealth() <= 0.0F || !this.mob.getSensing().hasLineOfSight(c)) continue;
			double d = this.mob.distanceToSqr(c);
			if (d <= best) { // abw:4557 <=
				closest = c;
				best = d;
			}
		}
		return closest;
	}

	// ---------------------------------------------------------------------------------------------
	// on.bK():256-299 游走（10 次采样 13/7/13，非 intensive，heaviest > -100 才建路）
	// ---------------------------------------------------------------------------------------------

	private void bK() {
		float heaviest = -100.0F;
		int ex = Mth.floor(this.mob.getX()), ey = Mth.floor(this.mob.getY()), ez = Mth.floor(this.mob.getZ());
		int sx = ex, sy = ey, sz = ez;
		boolean any = false;
		for (int i = 0; i < 10; i++) {
			int x = ex + this.mob.getRandom().nextInt(13) - 6;
			int y = ey + this.mob.getRandom().nextInt(7) - 3;
			int z = ez + this.mob.getRandom().nextInt(13) - 6;
			float w = this.mob.getWalkTargetValue(new BlockPos(x, y, z), this.mob.level());
			if (!any || w > heaviest) {
				any = true;
				heaviest = w;
				sx = x; sy = y; sz = z;
			}
		}
		if (heaviest > -100.0F) {
			Path p = this.mob.getNavigation().createPath(sx, sy, sz, 1);
			if (p != null) {
				this.path = p;
				this.mob.getNavigation().moveTo(p, 1.0D);
			}
		}
	}

	// ---------------------------------------------------------------------------------------------
	// og.findPathAwayFromXYZ:1296-1298 → abw.findEntityPathAwayFromXYZ:4763-4811（use_navigator=false）
	// ---------------------------------------------------------------------------------------------

	private Path findPathAwayFrom(int x, int y, int z, int minDistance, int maxDistance) {
		var level = this.mob.level();
		int ex = Mth.floor(this.mob.getX()), ey = Mth.floor(this.mob.getY()), ez = Mth.floor(this.mob.getZ());
		int minSq = minDistance * minDistance;
		double furthest = sq(ex - x, ey - y, ez - z);
		Path selected = null;
		MiteRngTables rng = MiteRngTables.shared(level);
		int idx = level.getRandom().nextInt(); // abw:4770 this.s.nextInt()
		int domain = maxDistance * 2 + 1;
		for (int attempt = 0; attempt < 16; attempt++) {
			idx++;
			int dx = rng.intMax[idx & 32767] % domain - maxDistance;
			int dy = rng.int7Minus3[++idx & 32767];
			idx++;
			int dz = rng.intMax[idx & 32767] % domain - maxDistance;
			int tx = ex + dx, ty = ey + dy, tz = ez + dz;
			for (int i = 0; i < 8 && MiteAiWorld.isAirOrPassableBlock(level, tx, ty - 1, tz, false); i++) ty--;
			for (int i = 0; i < 8 && !MiteAiWorld.isAirOrPassableBlock(level, tx, ty, tz, false); i++) ty++;
			double d = sq(tx - x, ty - y, tz - z);
			if (d >= minSq && d > furthest) {
				Path p = this.mob.getNavigation().createPath(tx, ty, tz, 1);
				if (p != null && p.getEndNode() != null) {
					Node end = p.getEndNode();
					double de = sq(end.x - x, end.y - y, end.z - z);
					if (de >= minSq && de > furthest) {
						furthest = de;
						selected = p;
					}
				}
			}
		}
		return selected;
	}

	private static double sq(double dx, double dy, double dz) {
		return dx * dx + dy * dy + dz * dz;
	}
}
