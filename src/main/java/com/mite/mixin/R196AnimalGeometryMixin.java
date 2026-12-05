package com.mite.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** nk:93-112 halves ordinary babies; rs.cc:170-180 overrides horses with gradual growth. */
@Mixin(LivingEntity.class)
public abstract class R196AnimalGeometryMixin {
	@Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
	private void mite$canonicalAnimalSize(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
		LivingEntity self = (LivingEntity)(Object)this;
		float width, height;
		if (self instanceof AbstractHorse) { width = 1.4F; height = 1.6F; }
		else if (self instanceof AbstractCow) { width = 0.9F; height = 1.3F; }
		else if (self instanceof Sheep) { width = 0.9F; height = 1.3F; }
		else if (self instanceof Pig) { width = 0.9F; height = 0.9F; }
		else if (self instanceof Chicken) { width = 0.3F; height = 0.7F; }
		else return;
		float scale = self.isBaby() ? 0.5F : 1.0F;
		if (self instanceof AbstractHorse horse) {
			int age = horse.getAge();
			scale = age >= 0 ? 1.0F : 0.5F + (float)(-64000 - age) / -64000 * 0.5F;
		}
		EntityDimensions original = cir.getReturnValue();
		cir.setReturnValue(original.scale(width * scale / original.width(), height * scale / original.height()));
	}

	/** Ordinary AI jumping uses of:1575, while rs:1087 rider jumping uses cn()*bt separately. */
	@Inject(method = "getJumpPower()F", at = @At("HEAD"), cancellable = true)
	private void mite$ordinaryHorseJump(CallbackInfoReturnable<Float> cir) {
		if ((Object)this instanceof AbstractHorse || (Object)this instanceof net.minecraft.world.entity.animal.golem.IronGolem)
			cir.setReturnValue(0.421F + ((LivingEntity)(Object)this).getJumpBoostPower());
	}

	/** rs:1106/1129: saddled rider branch steps one block, unmounted branch half a block. */
	@Inject(method = "maxUpStep", at = @At("HEAD"), cancellable = true)
	private void mite$horseStep(CallbackInfoReturnable<Float> cir) {
		if ((Object)this instanceof AbstractHorse horse) cir.setReturnValue(horse.getFirstPassenger() != null && horse.isSaddled() ? 1.0F : 0.5F);
		else if ((Object)this instanceof net.minecraft.world.entity.animal.golem.IronGolem) cir.setReturnValue(0.5F);
	}
}
