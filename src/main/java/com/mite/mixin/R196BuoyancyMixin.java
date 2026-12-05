package com.mite.mixin;

import com.mite.content.MiteStatusResistance;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 07 P1-2 R2：R196 浮力门（canonical {@code pp.isEntityBuoyant:14-25}）。
 *
 * <pre>
 * pp:14  private boolean isEntityBuoyant() {
 * pp:15     if (this.a.G) return true;                                    // 水平碰撞 → 仍可浮
 * pp:17     else if (this.a.isPreventedFromSwimmingDueToParalyzation())  // og:835-837 = speed factor < -0.5F
 * pp:18        return false;                                             // 麻痹 → 不浮（沉底/不能起浮）
 * ...
 * pp:29  public boolean a() { if (!this.isEntityBuoyant()) return false; ... }   // shouldExecute
 * pp:55  public boolean b() { return !this.isEntityBuoyant() ? false : super.b(); }  // shouldContinueToUse
 * </pre>
 *
 * <p>现代等价点：{@code FloatGoal.canUse():25-27}（{@code isInFluidDeeperThan(...) || isInLava()}）与
 * {@code tick():36-39}（{@code 0.8F} 随机起跳）。{@code Goal.shouldContinueToUse()} 默认即 {@code canUse()}
 * ⇒ 在 {@code canUse} HEAD 对「非浮（麻痹且无水平碰撞）」返回 {@code false} 同时覆盖执行与续用。
 *
 * <p><b>登记（未接的部分，禁自造）</b>：R196 浮力另经 {@code og:830}（旧 AI 入水起跳旗标 {@code bd}）作用于
 * **无 {@code pp} 的族**与玩家；且 R196 {@code pp} 显式挂在特定怪（地/火元素、食尸鬼、地狱犬、幽灵、暗影、
 * 隐形潜行者等），其中僵尸/狼/铁傀儡等族在现代**无 {@code FloatGoal}** ⇒ 该族需补「浮力 AI」，属 09 生物域（登记不做）。
 * <b>未游戏验证</b>。
 */
@Mixin(FloatGoal.class)
public class R196BuoyancyMixin {
	@Shadow
	@Final
	private Mob mob;

	@Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
	private void mite$r196BuoyancyGate(CallbackInfoReturnable<Boolean> cir) {
		if (!MiteStatusResistance.isBuoyant(this.mob)) {
			cir.setReturnValue(false);
		}
	}

	/**
	 * canonical {@code pp:40-51} 的 {@code e()}（**每 tick**，不是 3 tick 扫描）：
	 * <pre>
	 * pp:42-45  if (isEntityBuoyant()) {
	 *              if (world block at (x, v + f() + 0.5, z) == akc.h) this.a.y = 0.1F;   // 头在水里 ⇒ 直接上浮
	 * pp:46     else if (this.a.aD().nextFloat() &lt; 0.8F) this.a.j().a();                 // 否则 0.8 随机起跳
	 * </pre>
	 * 原版 {@code FloatGoal.tick()} 只有那一次 {@code nextFloat() < 0.8F}（同值同序 ⇒ 等价），**缺**的是
	 * "头在水中直接 {@code y=0.1F} 且**不抽随机**" 这一支。这里补上并 {@code cancel()}，保证：
	 * <ul>
	 *   <li>头在水中：**0 次**随机抽取，只置 motionY=0.1；</li>
	 *   <li>否则：落到原版 tick ⇒ 恰好 **1 次** {@code nextFloat()}（与 R196 相同）；</li>
	 *   <li>非浮（麻痹等）：整段不执行，也不抽随机（canUse 已 false，这里再加一道）。</li>
	 * </ul>
	 */
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void mite$r196BuoyancyTick(CallbackInfo ci) {
		if (!MiteStatusResistance.isBuoyant(this.mob)) {
			ci.cancel();
			return;
		}

		double headY = this.mob.getY() + this.mob.getEyeHeight() + 0.5D;
		net.minecraft.core.BlockPos head = net.minecraft.core.BlockPos.containing(
				this.mob.getX(), headY, this.mob.getZ());

		if (this.mob.level().getBlockState(head).is(net.minecraft.world.level.block.Blocks.WATER)) {
			net.minecraft.world.phys.Vec3 motion = this.mob.getDeltaMovement();
			this.mob.setDeltaMovement(motion.x, (double) 0.1F, motion.z);
			ci.cancel();
		}
	}
}
