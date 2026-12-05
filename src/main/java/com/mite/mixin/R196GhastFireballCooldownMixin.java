package com.mite.mixin;


import net.minecraft.world.entity.monster.Ghast;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 tj:94-132：射击计数 {@code bp} 是实体字段，每 tick 都跑（tj.bl），不因目标丢失而清零：
 * 有目标且 &lt;64 格可见 ⇒ {@code bp++}，20 发射后 {@code bp=-40}；否则 {@code bp>0} 时 {@code bp--}；
 * 数据位 16 = {@code bp>10}。宿主 GhastShootFireballGoal 在无目标时 stop、重获目标时 start 把
 * chargeTime 清 0 ⇒ 短暂丢目标即可绕过 -40 冷却（60 tick 一发变 20 tick）。本 mixin 让 goal 常驻、
 * start 不清零、无目标时按 canonical 递减并同步蓄力位。tj:114 的 -40 血月同样不变。
 */
@Mixin(targets = "net.minecraft.world.entity.monster.Ghast$GhastShootFireballGoal")
public abstract class R196GhastFireballCooldownMixin {
	@Shadow
	@Final
	private Ghast ghast;

	@Shadow
	public int chargeTime;

	@ModifyConstant(method = "tick", constant = @Constant(intValue = -40))
	private int mite$r196FireballInterval(int original) {
		return original; // tj:114 is exactly -40, including during a blood moon.
	}

	/** tj.bl 每 tick 执行计数分支 ⇒ goal 常驻。 */
	@Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
	private void mite$r196AlwaysRun(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(true);
	}

	/** tj.bp 为实体字段，仅构造时为 0。 */
	@Inject(method = "start", at = @At("HEAD"), cancellable = true)
	private void mite$r196KeepCharge(CallbackInfo ci) {
		ci.cancel();
	}

	/** tj:119-124 无目标（或 bq==null）分支：bp>0 ⇒ bp--；tj:126-132 同步蓄力位。 */
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoTargetDecay(CallbackInfo ci) {
		if (this.ghast.getTarget() == null) {
			if (this.chargeTime > 0) {
				this.chargeTime--;
			}
			this.ghast.setCharging(this.chargeTime > 10);
			ci.cancel();
		}
	}
}