package com.mite.mixin;

import net.minecraft.world.entity.ConversionTracker;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** R196 tr has no powder-snow conversion. Keep Skeleton's normal superclass tick. */
@Mixin(Skeleton.class)
public class R196SkeletonFreezeMixin {
	@org.spongepowered.asm.mixin.injection.Inject(method = "isShaking", at = @At("HEAD"), cancellable = true)
	private void mite$noConversionShaking(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false);
	}
	@Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ConversionTracker;tick()V"))
	private void mite$noStrayConversion(ConversionTracker<?> tracker) {
		// Conversion timers, sounds and entity replacement are all modern-only.
	}
}
