package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** R196 nn:1298-1306 evaluates the accumulated distance before counting the landing movement. */
@Mixin(Entity.class)
abstract class R196LandingDistanceMixin {
	@ModifyVariable(method = "checkFallDamage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private double mite$excludeLandingMovement(double movementY, double originalY, boolean onGround,
			BlockState state, BlockPos pos) {
		return onGround && (Object) this instanceof LivingEntity ? 0.0 : movementY;
	}
}
