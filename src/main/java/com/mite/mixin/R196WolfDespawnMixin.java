package com.mite.mixin;

import com.mite.content.MiteWitchAlly;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code sf.t():549-550}（可否 despawn）：
 * <pre>
 * return !this.is_witch_ally &amp;&amp; (this.ac > 2400 || this instanceof th) &amp;&amp; !this.bT() &amp;&amp; super.t();
 * </pre>
 * ⇒ **女巫盟友永不 despawn**。
 *
 * <p>端口：现代对应钩子 = {@code Mob.removeWhenFarAway(double)}（现代 wolf 无自有覆写 ⇒ 只能挂 {@code Mob}，
 * 并以 {@code instanceof Wolf} 门限定 —— 与 {@code R196SkeletonDropsMixin} 同法；
 * 现代 {@code checkDespawn:695/701} 是「距离 + 概率」两段，故此处直接对 {@code removeWhenFarAway} 返回 false 即覆盖两者）。
 * 注意：女巫召唤处另有 {@code setPersistenceRequired()}（canonical 为 {@code refreshDespawnCounter(-9600)}），
 * 两者语义不同（前者=永久，后者=延迟），本 mixin 负责**永不 despawn** 的 canonical 语义。
 */
@Mixin(Mob.class)
public abstract class R196WolfDespawnMixin {
	@Inject(method = "removeWhenFarAway", at = @At("HEAD"), cancellable = true)
	private void mite$r196WitchAllyNoDespawn(double distSqr, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof Wolf wolf && ((MiteWitchAlly) (Object) wolf).mite$isWitchAlly()) {
			cir.setReturnValue(false);   // sf:550 `!this.is_witch_ally && …`
		}
	}
}
