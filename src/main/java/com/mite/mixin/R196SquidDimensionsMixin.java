package com.mite.mixin;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.squid.Squid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 成年鱿鱼尺寸（SF-0061，canonical `sc.java:18-22`）：宽 0.95、高 0.95，眼高 = 高 × 0.85。
 *
 * <p>现代 `Squid` 用 `EntityType` 的 0.8×0.8（眼高 0.4），且没有可覆写的尺寸方法 ⇒ 在 `LivingEntity` 侧拦截
 * `getDefaultDimensions(Pose)` 并只对成年鱿鱼返回 `EntityDimensions.fixed(0.95F, 0.95F)`；眼高同法在 `Entity` 侧给出。
 * 幼体尺寸差异属 SF-0062，本条不动。
 */
@Mixin(LivingEntity.class)
public class R196SquidDimensionsMixin {
	@Inject(method = "getDefaultDimensions", at = @At("HEAD"), cancellable = true)
	private void mite$squidDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
		if ((Object) this instanceof Squid squid && !squid.isBaby()) {
			cir.setReturnValue(EntityDimensions.fixed(0.95F, 0.95F));
		}
	}
}