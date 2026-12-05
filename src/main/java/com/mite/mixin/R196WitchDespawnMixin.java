package com.mite.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Witch;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MOB-AUDIT（2026-10-29，动物/飞行链 P1-2）：女巫永不因距离消失。
 *
 * <pre>
 * canonical tv.java:299-302
 *   protected boolean t() { return false; }   // canDespawn() = false
 * </pre>
 *
 * <p>现代 {@code Raider}/{@code Mob.removeWhenFarAway(double)} 默认按距离概率清除 ⇒ 返回 false。
 *
 * <p>注入点选 {@code Mob#removeWhenFarAway} 而不是 {@code Witch}：26.3 的 {@code Witch} 没有覆写该方法
 * （声明在 {@code Mob.java:676}），Mixin 只能命中声明在目标类里的方法。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Mob.class)
public abstract class R196WitchDespawnMixin {

	@Inject(method = "removeWhenFarAway", at = @At("HEAD"), cancellable = true)
	private void mite$r196WitchNeverDespawn(double distanceToClosestPlayer, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof Witch) {
			cir.setReturnValue(false);
		}
	}
}
