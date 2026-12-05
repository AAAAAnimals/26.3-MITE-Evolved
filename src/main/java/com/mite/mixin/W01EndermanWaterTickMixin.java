package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** tg.c:129-131 applies water damage before its own state machine, not a second time in super.c. */
@Mixin(LivingEntity.class)
public class W01EndermanWaterTickMixin {
	@WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;isSensitiveToWater()Z"), require = 1, allow = 1)
	private boolean mite$noSecondOrdinaryEndermanWaterTick(LivingEntity self, Operation<Boolean> original) {
		return self.getType() != EntityTypes.ENDERMAN && original.call(self);
	}
}
