package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ul:169-176: no boat collision, nor collision with the entity riding the angler. */
@Mixin(FishingHook.class)
public abstract class R196FishingCollisionMixin {
	@Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
	private void mite$excludeBoat(Entity target, CallbackInfoReturnable<Boolean> cir) {
		FishingHook self = (FishingHook)(Object)this;
		if (target instanceof AbstractBoat || self.getOwner() != null && target == self.getOwner().getFirstPassenger()) cir.setReturnValue(false);
	}
}
