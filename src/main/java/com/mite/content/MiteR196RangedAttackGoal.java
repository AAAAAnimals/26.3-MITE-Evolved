package com.mite.content;

import java.util.EnumSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.phys.Vec3;

/**
 * canonical {@code qn.java:17-110}（R196 远程攻击 goal）的通用载体（F-0824）。
 *
 * <pre>
 * qn:19-23  构造：this.c = speed；this.g/this.h = 间隔；this.j = range * range * 4.0F（射程平方）
 * qn:35-45  a()  ：取 this.a.x()（目标），空则 false
 * qn:47-52  b()  ：a() || 导航未完成
 * qn:54-58  c()  ：清 target / seeTime / attackTime，attackTime = -1
 * qn:60-64  a(Vec3 end)：q.a(眼睛, end, 穿透策略, null) == null（originator 为 null ⇒ 不抽穿透 RNG）
 * qn:66-110 d()  ：距离平方取 target.getEyePosition … 见下文 tick 逐段
 * </pre>
 *
 * <p>与既有 {@link MiteR196SkeletonRangedGoal}（F-0388 已认证 SAME）逐行同构，差别只在参数化：
 * 骷髅走 {@code tr.java:5} 的 {@code new qn(this, 1.0, 20, 60, 15.0F)}（间隔 60、射程 15 ⇒ j=900、
 * 强度除 15），雪傀儡走 {@code sb.java:7} 的 {@code new qn(this, 1.25, 20, 10.0F)}（间隔 20、射程 10
 * ⇒ j=400、强度除 10）。四参构造在 canonical 里把 g 与 h 都置为同一间隔值。
 *
 * <p><b>未游戏验证</b>。
 *
 * @param <T> 同时是 {@link PathfinderMob}（需要导航/注视控制）与 {@link RangedAttackMob}（需要 performRangedAttack）
 */
public final class MiteR196RangedAttackGoal<T extends PathfinderMob & RangedAttackMob> extends Goal {
	private final T mob;
	/** canonical {@code qn:21} this.c = speed（导航速度乘数）。 */
	private final double speed;
	/** canonical {@code qn:20} this.h = 攻击间隔 tick（frenzy 时 × 0.67 截断）。 */
	private final int interval;
	/** canonical {@code qn:23} this.j = range * range * 4.0F。 */
	private final float rangeSquared;
	/** canonical {@code qn:23} 的 range 原值，用于强度归一 sqrt(distanceSq) / range。 */
	private final float range;

	private LivingEntity target;
	private int attackTime = -1;
	private int seeTime;

	public MiteR196RangedAttackGoal(T mob, double speed, int interval, float range) {
		this.mob = mob;
		this.speed = speed;
		this.interval = interval;
		this.range = range;
		// qn:23：this.j = par6 * par6 * 4.0F
		this.rangeSquared = range * range * 4.0F;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); // qn:24 的两个 flag
	}

	/** canonical {@code qn:35-45}。 */
	@Override
	public boolean canUse() {
		LivingEntity next = this.mob.getTarget();
		if (next == null) {
			return false;
		}
		this.target = next;
		return true;
	}

	/** canonical {@code qn:47-52}。 */
	@Override
	public boolean canContinueToUse() {
		return this.canUse() || !this.mob.getNavigation().isDone();
	}

	/** canonical {@code qn:54-58}。 */
	@Override
	public void stop() {
		this.target = null;
		this.seeTime = 0;
		this.attackTime = -1;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	/** canonical {@code qn:60-64}：qn 传 null originator ⇒ 穿透判定不抽 RNG。 */
	private boolean clear(Vec3 end) {
		return MiteRaycast.performVsBlocks(this.mob.level(), this.mob.getEyePosition(), end,
				MiteRaycastPolicies.FOR_PIERCING_PROJECTILE, null) == null;
	}

	/** canonical {@code qn:66-110}。 */
	@Override
	public void tick() {
		if (this.target == null) {
			return;
		}
		// qn:67 距离用 eye 的 x/z 与 boundingBox.minY
		double distanceSq = this.mob.distanceToSqr(this.target.getX(), this.target.getBoundingBox().minY,
				this.target.getZ());
		// qn:68-72 先打眼睛，看不见再打「脚上方 0.25 身高」
		boolean visible = this.clear(this.target.getEyePosition());
		if (!visible) {
			visible = this.clear(new Vec3(this.target.getX(),
					this.target.getY() + this.target.getBbHeight() * 0.25F, this.target.getZ()));
		}
		if (visible) {
			++this.seeTime;
		} else {
			this.seeTime = 0;
		}
		// qn:74-78 射程内且持续可见 20 tick ⇒ 停走，否则走向目标
		if (distanceSq <= (double) this.rangeSquared && this.seeTime >= 20) {
			this.mob.getNavigation().stop();
		} else {
			this.mob.getNavigation().moveTo(this.target, this.speed);
		}
		// qn:80 注视
		this.mob.getLookControl().setLookAt(this.target, 30.0F, 30.0F);
		// qn:82-108 攻击节拍
		if (--this.attackTime == 0) {
			if (distanceSq > (double) this.rangeSquared || !visible) {
				return;
			}
			float strength = (float) Math.sqrt(distanceSq) / this.range;
			if (strength < 0.1F) {
				strength = 0.1F;
			}
			if (strength > 1.0F) {
				strength = 1.0F;
			}
			// qn:96 发射点必须是空气或可穿透方块（include_liquid = true）
			if (MiteAiWorld.isAirOrPassableBlock(this.mob.level(), Mth.floor(this.mob.getX()),
					Mth.floor(this.mob.getEyeY()), Mth.floor(this.mob.getZ()), true)) {
				this.mob.performRangedAttack(this.target, strength);
			}
			this.attackTime = this.effectiveInterval();
		} else if (this.attackTime < 0) {
			this.attackTime = this.effectiveInterval();
		}
	}

	/** canonical {@code qn:100,105} ⇒ {@code tr:5}/{@code sb:7} 间隔；frenzy 时 (int)(interval * 0.67F)。 */
	private int effectiveInterval() {
		return MiteFrenzy.isFrenzied(this.mob) ? (int) ((float) this.interval * 0.67F) : this.interval;
	}
}