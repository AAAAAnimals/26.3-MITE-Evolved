package com.mite.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.server.level.ServerLevel;

/**
 * O-296（FS-AI-DET-01）：把**所有**原版近战 goal（{@code MeleeAttackGoal} 及其子类
 * {@code ZombieAttackGoal} 等）的两处偏离 R196 的门去掉。
 *
 * <pre>
 * canonical qa.a():25-86（EntityAIAttackOnCollide）
 *   —— 每 tick 都可重新决策：没有"距上次 canUse 不足 N tick 就直接 false"的冷却门
 *   —— 路径每 tick 直接 navigator.createPath(target)：没有 5% 的随机重取抽取
 *
 * modern MeleeAttackGoal
 *   :34-37  long time = level().getGameTime();
 *           if (time - this.lastCanUseCheck &lt; 20L) return false;      ← 20 tick 门（R196 无）
 *   :97-103 (... || this.mob.getRandom().nextFloat() &lt; 0.05F)        ← 5% 随机重取（R196 无）
 * </pre>
 *
 * <p>做法（= 清单允许的"注入同义门"）：
 * <ol>
 *   <li>{@code canUse} HEAD：把 {@code lastCanUseCheck} 抬到 {@code now - 20}，让 {@code time - last < 20} 恒假；</li>
 *   <li>{@code tick} 里那唯一的 {@code RandomSource.nextFloat()} 重定向为常量 1.0F：
 *       既让 {@code < 0.05F} 恒假，也**不消费任何随机数**（与 R196 不抽随机一致）。</li>
 * </ol>
 *
 * <p>R196 的附加门（箭压制、仙人掌边缘、目标类过滤）由 {@link com.mite.content.MiteMeleeAttackGoal} 在
 * canonical 使用者（僵尸等）上逐行实现；本 mixin 只负责把通用门对齐。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(MeleeAttackGoal.class)
public abstract class R196MeleeAttackSimplifyMixin {
	@Shadow
	@Final
	protected PathfinderMob mob;

	@Shadow
	private long lastCanUseCheck;

	@Shadow
	@Final
	private double speedModifier;

	@Shadow
	@Final
	private boolean followingTargetEvenIfNotSeen;

	@Shadow
	private int ticksUntilNextAttack;

	/** qa.h（重新寻路倒计时，qa:122-124）；仅 AI-A18 苦力怕分支用。 */
	@org.spongepowered.asm.mixin.Unique
	private int mite$qaRepath;

	/** 去掉 20 tick 的 canUse 冷却门。 */
	@Inject(method = "canUse", at = @At("HEAD"))
	private void mite$r196NoTwentyTickCanUseGate(CallbackInfoReturnable<Boolean> cir) {
		this.lastCanUseCheck = this.mob.level().getGameTime() - 20L;
	}

	/**
	 * FS-AI-DET-02：canonical {@code qa:55-76} 的**仙人掌边缘门**。
	 *
	 * <p>注：早期版本曾在此加 {@code @Redirect(tick, nextFloat) → 1.0F} 去掉 5% 路径重取抽取，
	 * 但下方 {@code mite$r196FullTickReplacement}（HEAD cancellable）对 R196 生物整段取消
	 * {@code tick}，该 Redirect 永不触发（死注入，碰撞审计
	 * {@code W06/W06-AUDIT-20261027.json} 判 DEAD-INJECTION）⇒ 已删除：抽签消失由
	 * {@code tick} 整段替换自然承载（canonical {@code qa:114-116} 的 tick 本就不抽随机）。
	 *
	 * <pre>
	 * qa:55-76（a() 内）
	 *   if (this.ticks_suppressed &lt; 1
	 *       &amp;&amp; this.b.getTicksExistedWithOffset() % 10 == 0
	 *       &amp;&amp; this.b.d(target) &lt; 3.0F
	 *       &amp;&amp; !this.b.hasLineOfStrikeAndTargetIsWithinStrikingDistance(target)) {
	 *      rc = physicalReach(foot+0.75H → target center); if (rc == null) rc = physicalReach(foot+0.25H → …);
	 *      if (!(rc != null &amp;&amp; rc.block == cactus &amp;&amp; canBeDamagedByCacti())) {
	 *         navigator.tryMoveToXYZ(target, 2.0); lookAt(target,30,30); swingArm();
	 *      }
	 *   }
	 * </pre>
	 *
	 * <p>vanilla {@code MeleeAttackGoal} 没有 {@code ticks_suppressed} 载体，且 {@code canUse} 一旦返回 true
	 * 就会在 {@code start()} 里直接 {@code moveTo(path)} ⇒ 端口把"隔着仙人掌够不到"表达为**本次 canUse 返回 false**
	 * （不发起近战走位）。判定完全复用 {@link MiteAiWorld#hasLineOfStrikeAndTargetIsWithinStrikingDistance}
	 * 与 {@link com.mite.content.MiteRaycast#forPhysicalReach}（与 {@code MiteMeleeAttackGoal} 同一份实现）。
	 */
	@Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
	private void mite$r196CactusEdgeGate(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity target = this.mob.getTarget();

		if (target == null) {
			return;
		}

		// nn.getTicksExistedWithOffset() = tickCount + entityId * 47
		if ((this.mob.tickCount + this.mob.getId() * 47) % 10 != 0) {
			return;
		}

		if (this.mob.distanceTo(target) >= 3.0F) {
			return;
		}

		if (com.mite.content.MiteAiWorld.hasLineOfStrikeAndTargetIsWithinStrikingDistance(this.mob, target)) {
			return;
		}

		net.minecraft.world.phys.Vec3 limit = target.getBoundingBox().getCenter();
		com.mite.content.MiteRaycastCollision collision = com.mite.content.MiteRaycast.forPhysicalReach(
				this.mob.level(), atHeight(0.75F), limit);

		if (collision == null) {
			collision = com.mite.content.MiteRaycast.forPhysicalReach(this.mob.level(), atHeight(0.25F), limit);
		}

		boolean edgingPrevented = collision != null && collision.blockHit() != null
				&& this.mob.level().getBlockState(collision.blockHit()).is(net.minecraft.world.level.block.Blocks.CACTUS)
				&& !(this.mob instanceof net.minecraft.world.entity.monster.cubemob.AbstractCubeMob);

		if (edgingPrevented) {
			cir.setReturnValue(false);
		}
	}

	/** canonical {@code getFootPosPlusFractionOfHeight(f)}。 */
	private net.minecraft.world.phys.Vec3 atHeight(float fraction) {
		return new net.minecraft.world.phys.Vec3(this.mob.getX(),
				this.mob.getY() + this.mob.getBbHeight() * fraction, this.mob.getZ());
	}

	/**
	 * PORT-MELEE-DISTANCE-SPEED-O1：canonical {@code qf:36-53}（EntityAIAttackOnCollide.e()）——
	 * 每 tick 看向目标（30/30）；以 {@code (bbWidth*2)^2} 为贴身阈值、用目标 {@code bbox.minY} 计算距离平方；
	 * 速度三档 {@code 0.8}（默认）/{@code 1.33}（{@code gapSq < d2 < 16}）/{@code 0.6}（{@code d2 < 225}）；
	 * 冷却递减，命中距离内且冷却归零时攻击并把冷却重置为 **20 刻**。
	 * 现代 {@code MeleeAttackGoal.tick} 是「单一速度 + 逐步寻路 + 自己的节拍」，故整体替换。
	 */
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void mite$r196DistanceSpeed(CallbackInfo ci) {
		LivingEntity target = this.mob.getTarget();

		if (target == null) {
			ci.cancel();
			return;
		}

		this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);

		if (!(this.mob instanceof net.minecraft.world.entity.animal.feline.Ocelot)) { // J11-17: R196 qa for all melee mobs; qf only rx (ocelot)
			// AI-A18：苦力怕 tf.java:15 用 qa(this,1.0,false)，非 qf 三档 ⇒ 按 qa.e():115-153
			// （ticks_suppressed 箭压制苦力怕不涉及；EntityAnimalWatcher 挖掘分支不适用）。
			if ((this.followingTargetEvenIfNotSeen || this.mob.getSensing().hasLineOfSight(target)) && --this.mite$qaRepath <= 0) { // qa:122 e=false
				this.mite$qaRepath = 4 + this.mob.getRandom().nextInt(7); // qa:123
				this.mob.getNavigation().moveTo(target, this.speedModifier); // qa:124
			}
			this.ticksUntilNextAttack = Math.max(this.ticksUntilNextAttack - 1, 0); // qa:127
			if (this.ticksUntilNextAttack <= 0
					&& com.mite.content.MiteAiWorld.hasLineOfStrikeAndTargetIsWithinStrikingDistance(this.mob, target)) { // qa:129
				this.ticksUntilNextAttack = 20;
				if (!this.mob.getMainHandItem().isEmpty()) this.mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT); // qa:131-133
				if (this.mob.level() instanceof ServerLevel server) this.mob.doHurtTarget(server, target); // qa:135
			}
			ci.cancel();
			return;
		}

		double gap = this.mob.getBbWidth() * 2.0F;
		double gapSq = gap * gap;
		double distSq = this.mob.distanceToSqr(target.getX(), target.getBoundingBox().minY, target.getZ());
		double speed = 0.8;

		if (distSq > gapSq && distSq < 16.0) {
			speed = 1.33;
		} else if (distSq < 225.0) {
			speed = 0.6;
		}

		this.mob.getNavigation().moveTo(target, speed);
		this.ticksUntilNextAttack = Math.max(this.ticksUntilNextAttack - 1, 0);

		if (distSq <= gapSq && this.ticksUntilNextAttack <= 0) {
			this.ticksUntilNextAttack = 20;

			if (this.mob.level() instanceof ServerLevel server) {
				this.mob.doHurtTarget(server, target);
			}
		}

		ci.cancel();
	}
}
