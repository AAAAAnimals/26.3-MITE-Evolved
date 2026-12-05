package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Giant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Restore R196 giant dimensions (3.6 x 10.8) while leaving every other entity unchanged. */
@Mixin(Entity.class)
public abstract class R196GiantDimensionsMixin {
	@Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
	private void mite$r196GiantDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
		if ((Object) this instanceof Giant) {
			EntityDimensions current = cir.getReturnValue();
			cir.setReturnValue(EntityDimensions.scalable(current.width(), 10.8F));
		}
	}
}
