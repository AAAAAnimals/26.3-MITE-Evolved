package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.squid.Squid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 鱿鱼眼高 = 高度 × 0.85（SF-0061，canonical {@code sc.java:20-22} + {@code of.java:2301-2303}
 * {@code public float f() { return this.P * 0.85F; }}；{@code of.java:2313-2315} 的
 * {@code getEyePosY() = this.v + this.f()} 证明 {@code f()} 就是眼高）。
 *
 * <p>26.3 的 {@code Entity#getEyeHeight(Pose)} 是
 * {@code return this.getDimensions(pose).eyeHeight();}（{@code Entity.java:3593-3595}），
 * 旧的 {@code getEyeHeight(Pose, EntityDimensions)} 重载已不存在，故改钩前者。
 */
@Mixin(Entity.class)
public class R196SquidEyeHeightMixin {
	@Inject(method = "getEyeHeight(Lnet/minecraft/world/entity/Pose;)F",
			at = @At("HEAD"), cancellable = true)
	private void mite$squidEyeHeight(Pose pose, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof Squid) {
			EntityDimensions dimensions = ((Entity) (Object) this).getDimensions(pose);
			cir.setReturnValue(dimensions.height() * 0.85F);
		}
	}
}
