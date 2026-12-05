package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteStatusResistance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** R196 of:1772-1775: post-move upward climb velocity requires horizontal collision. */
@Mixin(LivingEntity.class)
public class R196ClimbSpeedMixin {
	@WrapOperation(method = "handleRelativeFrictionAndCalculateMovement",
			at = @At(value = "NEW", target = "net/minecraft/world/phys/Vec3"))
	private Vec3 mite$r196ClimbSpeed(double x, double y, double z, Operation<Vec3> original) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self.horizontalCollision && self.onClimbable()) {
			return original.call(x, (double) MiteStatusResistance.climbingSpeed(self), z);
		}
		// Host jumping/powder-snow branch passed constant 0.2; retain post-move velocity.
		return self.getDeltaMovement();
	}
}
