package com.mite.mixin;

import net.minecraft.world.entity.ambient.Bat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MOB-AUDIT（2026-10-29，动物/飞行链 P1-7）：普通蝙蝠不推挤实体。
 *
 * <pre>
 * canonical ro.java:84-89
 *   protected void bj() {                 // applyEntityCollision 的循环体
 *      if (this.isVampireBat() || this.isNightwing()) super.bj();
 *   }
 * </pre>
 *
 * <p>现代 {@code Bat} 覆写 {@code LivingEntity.pushEntities:95}（标准推挤）⇒ 普通蝙蝠会把玩家/生物推开，与 R196 不符。
 * 只有吸血蝠（含巨吸血蝠）与夜翼保留推挤。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Bat.class)
public abstract class R196BatNoPushMixin {

	@Inject(method = "pushEntities", at = @At("HEAD"), cancellable = true)
	private void mite$r196BatNoPush(CallbackInfo ci) {
		Object self = this;

		if (self instanceof com.mite.content.MiteVampireBat || self instanceof com.mite.content.MiteNightwing) {
			return; // ro.java:86-88：吸血蝠/夜翼保留
		}

		ci.cancel();
	}
}
