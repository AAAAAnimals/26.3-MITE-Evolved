package com.mite.content;

import java.util.EnumSet;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.phys.Vec3;

/**
 * R196 原版 Blaze 的攻击状态机（{@code td.a(nn,float):89-130}），在**原版 {@code Blaze}** 上运行
 * （见 {@link MiteBlazeState} 的 B 裁决说明）。
 *
 * <p>节拍（R196）：进入攻击后 {@code 20} tick 蓄力 → 第 2..4 发各 {@code 6} tick → 结束再 {@code 20} tick；
 * 第 1 步不出弹（仅蓄力），第 2..4 步各出一发小火球；近战距离 &lt; 2.0F 时改为 {@code 20} tick 近战。
 * 火球预测：{@code lead = pow(distanceSq, 0.42) * 2}，再乘 {@code min(0.5F + nextFloat(), 1.0F)}；
 * 散布 {@code sqrt(distance) * 0.25F} 的高斯偏移（RNG 抽取顺序与 R196 一致）。
 */
public final class MiteBlazeAttackGoal extends Goal {
	private final Blaze blaze;
	private final MiteBlazeState state;
	private int attackCooldown;
	private int attackStep;

	public MiteBlazeAttackGoal(Blaze blaze, MiteBlazeState state) {
		this.blaze = blaze;
		this.state = state;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		LivingEntity target = this.blaze.getTarget();
		return target != null && target.isAlive() && this.blaze.canAttack(target);
	}

	@Override
	public boolean canContinueToUse() {
		return this.canUse();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		this.attackCooldown = 0;
		this.attackStep = 0;
		this.state.mite$setCharged(false);
	}

	@Override
	public void stop() {
		this.attackStep = 0;
		this.state.mite$setCharged(false);
	}

	@Override
	public void tick() {
		if (this.attackCooldown > 0) {
			this.attackCooldown--;
		}

		LivingEntity target = this.blaze.getTarget();

		if (target == null || !target.isAlive()) {
			return;
		}

		// on.bl:35 `bn = bJ()`（tm/td 不覆写 ⇒ false），仅 td.a:129 远程分支置 true。
		boolean bn = false;
		float distance = this.blaze.distanceTo(target);

		// on.bl:110-121：td 专属穿透射线 `getPrimaryPointOfAttack → target.getCenterPoint` 无方块碰撞，
		// 或 hasLineOfStrike(target) 时才调 td.a(target, dist)。端口以 #40 MiteRaycast（眼高→目标）
		// 与 MiteAiWorld.hasLineOfStrike 等价表达两条件之「或」。
		boolean canSee = this.blaze.level() instanceof ServerLevel serverLevel
				&& (MiteRaycast.canEntityBeSeenFrom(serverLevel, target, this.blaze.getX(), this.blaze.getEyeY(),
						this.blaze.getZ(), Double.MAX_VALUE, false)
						|| MiteAiWorld.hasLineOfStrike(this.blaze, target));

		if (canSee) {
			bn = this.attack(target, distance);
		}

		// on.bl:129-142：!bn && j != null && getTicksExistedWithOffset() % 8 == 0 ⇒ 重取目标路径
		// （path != null 才替换；max_path_length 由现代导航 FOLLOW_RANGE 承接，登记适配近似）。
		if (!bn && (this.blaze.tickCount + this.blaze.getId() * 47) % 8 == 0) {
			net.minecraft.world.level.pathfinder.Path path = this.blaze.getNavigation().createPath(target, 1);
			if (path != null) {
				this.blaze.getNavigation().moveTo(path, 1.0);
			}
		}
	}

	/** canonical td.a(nn,float):90-131；返回 {@code bn}（仅远程分支为 true）。 */
	private boolean attack(LivingEntity target, float distance) {
		// td:91 近战门 = `aC <= 0 && par2 < 2.0F && 竖直重叠`；门不成立落入 `else if (par2 < 30.0F)` 射击分支。
		if (this.attackCooldown <= 0 && distance < 2.0F
				&& target.getBoundingBox().maxY > this.blaze.getBoundingBox().minY
				&& target.getBoundingBox().minY < this.blaze.getBoundingBox().maxY) {
			this.attackCooldown = 20;
			this.blaze.doHurtTarget((ServerLevel) this.blaze.level(), target);
			return false;
		}

		if (distance >= 30.0F) {
			return false;
		}

		// td:95-101：lead 及其 nextFloat 在 aC==0 门（td:102）之前每 tick 抽取。
		double dx = target.getX() - this.blaze.getX();
		double dy = target.getBoundingBox().minY + target.getBbHeight() / 2.0F
				- (this.blaze.getY() + this.blaze.getBbHeight() / 2.0F);
		double dz = target.getZ() - this.blaze.getZ();
		float lead = (float) Math.pow(dx * dx + dy * dy + dz * dz, 0.42) * 2.0F;
		lead *= Math.min(0.5F + this.blaze.getRandom().nextFloat(), 1.0F);
		// AI-M15：td:100-101 getPredictedPosX/Z（nn.java:3100-3120，玩家用 last_received_motion）。
		dx = MiteLastReceivedMotion.predictedPosX(target, lead) - this.blaze.getX();
		dz = MiteLastReceivedMotion.predictedPosZ(target, lead) - this.blaze.getZ();

		if (this.attackCooldown == 0) {
			this.attackStep++;

			if (this.attackStep == 1) {
				this.attackCooldown = 20;
				this.state.mite$setCharged(true);
			} else if (this.attackStep <= 4) {
				this.attackCooldown = 6;
			} else {
				this.attackCooldown = 20;
				this.attackStep = 0;
				this.state.mite$setCharged(false);
			}

			if (this.attackStep > 1 && this.blaze.level() instanceof ServerLevel serverLevel) {
				// td:116-117：`var9 = ls.c(par2) * 0.5F; var9 *= 0.5F`；ls.java:14-16 `c(float) = (float) Math.sqrt`
				// ⇒ sqrt(距离)×0.25（旧端口误读为 floor，已按 canonical 改回）。
				float spread = (float) Math.sqrt(distance) * 0.5F;
				spread *= 0.5F;
				// td:118 level event 1009（R196 客户端 = "mob.ghast.fireball"）→ 26.3 SOUND_GHAST_FIREBALL。
				serverLevel.levelEvent(null, net.minecraft.world.level.block.LevelEvent.SOUND_GHAST_FIREBALL,
						this.blaze.blockPosition(), 0);
				// td:121：nextGaussian 先 x 后 z。
				double fx = dx + this.blaze.getRandom().nextGaussian() * spread;
				double fz = dz + this.blaze.getRandom().nextGaussian() * spread;
				SmallFireball fireball = new SmallFireball(this.blaze.level(), this.blaze, new Vec3(fx, dy, fz));
				fireball.setPos(this.blaze.getX(), this.blaze.getY() + this.blaze.getBbHeight() / 2.0F + 0.5,
						this.blaze.getZ());
				serverLevel.addFreshEntity(fireball);
			}
		}

		// td:128-129：每个远程 tick 转身朝向预判点并置 bn。
		float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
		this.blaze.setYRot(yaw);
		this.blaze.setYBodyRot(yaw);
		return true;
	}
}