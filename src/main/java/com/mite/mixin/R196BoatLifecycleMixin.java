package com.mite.mixin;

import com.mite.content.MiteBoatState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/** sq:163-225/360-390/407-416: splash state, moving wake and environmental contacts. */
@Mixin(AbstractBoat.class)
public abstract class R196BoatLifecycleMixin implements MiteBoatState {
	@Shadow private float outOfControlTicks;
	@Unique private boolean mite$hasMadeSplash;
	@Unique private double mite$speedBeforeMove;
	@Unique private long mite$lastBoatBump;
	@Override public double mite$boatSpeedBeforeMove() { return this.mite$speedBeforeMove; }
	@Override public boolean mite$claimBoatBump(long time, boolean client) {
		if (client ? time <= this.mite$lastBoatBump + 20L : time < this.mite$lastBoatBump + 20L) return false;
		this.mite$lastBoatBump = time;
		return true;
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$noModernSubmergedEjection(CallbackInfo ci) { this.outOfControlTicks = 0.0F; }

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/VehicleEntity;tick()V", shift = At.Shift.AFTER))
	private void mite$legacyWakeAndSplash(CallbackInfo ci) {
		AbstractBoat boat = (AbstractBoat) (Object) this;
		var level = boat.level();
		var random = boat.getRandom();
		double legacyY = boat.getY() + (double) 0.3F;
		if (!this.mite$hasMadeSplash && !level.isClientSide()
				&& (com.mite.content.MiteFluidQuery.scanWater(com.mite.content.MiteFluidQuery.skewWaterBox(boat.getBoundingBox()), null, level, false)
						|| level.getBlockState(BlockPos.containing(boat.getX(), legacyY - 0.2, boat.getZ())).is(Blocks.WATER)
						&& !com.mite.content.MiteBoatLifecycle.hasRestingBlock(boat))) {
			boat.playSound(com.mite.content.MiteSounds.R196_BOAT_SPLASH, 0.1F,
					1.0F + (random.nextFloat() - random.nextFloat()) * 0.4F);
			this.mite$hasMadeSplash = true;
		}
		var motion = boat.getDeltaMovement();
		this.mite$speedBeforeMove = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
		if (this.mite$speedBeforeMove > 0.25 * 0.75) {
			double cosine = Math.cos(boat.getYRot() * Math.PI / 180.0);
			double sine = Math.sin(boat.getYRot() * Math.PI / 180.0);
			for (int i = 0; i < 1.0 + this.mite$speedBeforeMove * 60.0; i++) {
				double along = random.nextFloat() * 2.0F - 1.0F;
				double side = (random.nextInt(2) * 2 - 1) * 0.7;
				double x, z;
				if (random.nextBoolean()) {
					x = boat.getX() - cosine * along * 0.8 + sine * side;
					z = boat.getZ() - sine * along * 0.8 - cosine * side;
				} else {
					x = boat.getX() + cosine + sine * along * 0.7;
					z = boat.getZ() + sine - cosine * along * 0.7;
				}
				level.addParticle(ParticleTypes.SPLASH, x, legacyY - 0.125, z, motion.x, motion.y, motion.z);
			}
		}
	}

	@Inject(method = "tickBubbleColumn", at = @At("HEAD"), cancellable = true)
	private void mite$noModernBubbleRocking(CallbackInfo ci) { ci.cancel(); }

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;push(Lnet/minecraft/world/entity/Entity;)V"))
	private void mite$onlyPushNearbyBoats(AbstractBoat boat, Entity entity, Operation<Void> original) {
		if (entity instanceof AbstractBoat && entity != boat.getFirstPassenger()) original.call(boat, entity);
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$clearSnowAndLilyPads(CallbackInfo ci) {
		AbstractBoat boat = (AbstractBoat) (Object) this;
		if (boat.level().isClientSide() || boat.isRemoved()) return;
		for (int corner = 0; corner < 4; corner++) {
			int x = (int) Math.floor(boat.getX() + (corner % 2 - 0.5) * 0.8);
			int z = (int) Math.floor(boat.getZ() + (corner / 2 - 0.5) * 0.8);
			for (int dy = 0; dy < 2; dy++) {
				BlockPos pos = new BlockPos(x, (int) Math.floor(boat.getY() + (double) 0.3F) + dy, z);
				var block = boat.level().getBlockState(pos);
				if (block.is(Blocks.SNOW)) boat.level().removeBlock(pos, false);
				else if (block.is(Blocks.LILY_PAD)) boat.level().destroyBlock(pos, true, boat);
			}
		}
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveSplashState(ValueOutput out, CallbackInfo ci) { out.putBoolean("has_made_splash_sound", this.mite$hasMadeSplash); }
	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$loadSplashState(ValueInput in, CallbackInfo ci) { this.mite$hasMadeSplash = in.getBooleanOr("has_made_splash_sound", false); }
}
