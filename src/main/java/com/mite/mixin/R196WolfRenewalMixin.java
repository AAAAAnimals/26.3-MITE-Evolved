package com.mite.mixin;

import com.mite.content.MiteWitchAlly;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 狼敌对状态的**续期钩子**（`sf:306-315` + `sf:316-330`）——女巫狼批（`e135053`）的登记余项落码。
 *
 * <pre>
 * sf:316-330  public void d(of par1) {                       // = setTarget
 *                if (par1 == null || par1 != this.d()) {
 *                   super.d(par1);
 *                   if (this.m() != null) {                  // 有目标
 *                      this.startTargetCountdown();          // ⇒ 续期 800±100
 *                      if (this.m() instanceof uf &amp;&amp; !this.bT()) this.setHostileToPlayers(true);
 *                   } } }
 * sf:306-315  public EntityDamageResult attackEntityAsMob(nn target) {
 *                ... if (result.entityWasNegativelyAffected()) {
 *                       if (result.entityWasDestroyed()) this.d(null);   // 击杀 ⇒ 清目标
 *                       else this.startTargetCountdown(); }              // 命中未杀 ⇒ 续期
 * </pre>
 *
 * <p><b>现代承载</b>：{@code Mob.setTarget(LivingEntity)}（`Mob.java:252`）与
 * {@code Mob.doHurtTarget(ServerLevel, Entity):1380}`（返回 {@code boolean} = 是否实际受伤）均**声明在 {@code Mob}**
 * ⇒ 只能挂 {@code Mob} 并以 {@code instanceof Wolf} 门限定（与 {@link R196WolfDespawnMixin} 同法）。
 *
 * <p><b>登记（适配）</b>：① 「负效果」以 {@code doHurtTarget} 返回 {@code true} 近似 canonical
 * {@code entityWasNegativelyAffected()}；② canonical `d()` 的「目标确有变化」门以**旧值捕获比较**等价表达；
 * ③ **未落**：`sf:583 onFleeing()`（现代无统一「开始逃跑」钩子）与 `sf:193-199 isAttacking`（仅影响外观/音）。
 */
@Mixin(Mob.class)
public abstract class R196WolfRenewalMixin {
	@Unique
	private LivingEntity mite$r196OldTarget;

	@Inject(method = "setTarget", at = @At("HEAD"))
	private void mite$r196CaptureOldTarget(LivingEntity target, CallbackInfo ci) {
		if ((Object) this instanceof Wolf) {
			this.mite$r196OldTarget = ((Mob) (Object) this).getTarget();
		}
	}

	@Inject(method = "setTarget", at = @At("TAIL"))
	private void mite$r196RenewOnTargetSet(LivingEntity target, CallbackInfo ci) {
		if (!((Object) this instanceof Wolf wolf)) {
			return;
		}

		// canonical sf:317「par1 == null || par1 != this.d()」：目标确有变化才走
		if (target == this.mite$r196OldTarget) {
			return;
		}

		this.mite$r196OldTarget = target;

		if (target != null) {
			((MiteWitchAlly) (Object) wolf).mite$startTargetCountdown();   // sf:322

			if (target instanceof Player && !wolf.isTame()) {              // sf:324-326
				((MiteWitchAlly) (Object) wolf).mite$setHostileToPlayers(true);
			}
		}
	}

	@Inject(method = "doHurtTarget", at = @At("RETURN"))
	private void mite$r196RenewOnMeleeHit(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof Wolf wolf) || !Boolean.TRUE.equals(cir.getReturnValue())) {
			return;   // canonical sf:308/310：无负效果 ⇒ 不续期、不清目标
		}

		if (target != null && !target.isAlive()) {
			wolf.setTarget(null);                                          // sf:311 `this.d(null)`
		} else {
			((MiteWitchAlly) (Object) wolf).mite$startTargetCountdown();   // sf:313
		}
	}
}
