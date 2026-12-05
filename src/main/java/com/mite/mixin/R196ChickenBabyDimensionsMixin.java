package com.mite.mixin;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.chicken.Chicken;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A-419 baby half: R196 nk.java:31-44,93-112 scales the adult size by 0.5 on both axes, so a baby
 * chicken is 0.15F x 0.35F. Modern Chicken.BABY_DIMENSIONS is 0.3F x 0.4F (Chicken.java:58-61),
 * returned by getDefaultDimensions for the baby pose. The baby cow size is not fixed here: the audit
 * entry explicitly leaves the modern baby cow dimensions for a separate check.
 * 未游戏验证。
 */
@Mixin(Chicken.class)
public abstract class R196ChickenBabyDimensionsMixin {
	@Inject(method = "getDefaultDimensions", at = @At("HEAD"), cancellable = true)
	private void mite$r196BabyChicken(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
		if (((Chicken) (Object) this).isBaby()) {
			cir.setReturnValue(EntityDimensions.scalable(0.15F, 0.35F));
		}
	}
}
