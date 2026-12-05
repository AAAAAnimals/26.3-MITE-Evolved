package com.mite.mixin;

import net.minecraft.util.Mth;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/** sq:188-324,403-406: discrete submergence, speed cap, move then inertia, empty-boat drag. */
@Mixin(AbstractBoat.class)
public abstract class R196BoatMotionMixin {
	@Unique private float mite$phase;
	@Unique private double mite$acceleration = 0.07;
	@Unique private double mite$previousX;
	@Unique private double mite$previousZ;
	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$captureHeadingOrigin(CallbackInfo ci) {
		AbstractBoat boat = (AbstractBoat) (Object) this;
		this.mite$previousX = boat.getX();
		this.mite$previousZ = boat.getZ();
	}
	@Inject(method = "<init>", at = @At("RETURN"))
	private void mite$wavePhase(CallbackInfo ci) {
		this.mite$phase = (float)(((AbstractBoat)(Object)this).getRandom().nextFloat() * Math.PI * 2.0);
		((AbstractBoat) (Object) this).refreshDimensions();
	}
	/** sq:23: unlike the modern 1.375x0.5625 hull, the legacy collision box is 1.5x0.6. */
	public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
		return net.minecraft.world.entity.EntityDimensions.fixed(1.5F, 0.6F);
	}
	/**
	 * Keep the solid hull at the same coordinates as the player standing on it.
	 * VecDeltaCodec's 1/4096 rounding can place the client hull above the feet;
	 * native Shapes then misses its top and server collision pulls the player back.
	 * Use the host's existing full-precision packet path; retain R196 interpolation.
	 */
	public boolean getRequiresPrecisePosition() {
		return true;
	}
	@Inject(method = "floatBoat", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalBuoyancy(CallbackInfo ci) {
		ci.cancel();
		AbstractBoat boat = (AbstractBoat)(Object)this;
		Vec3 motion = boat.getDeltaMovement();
		float submergence = 0.0F;
		for (int i = 0; i < 10; i++) {
			double sampleY = com.mite.content.MiteBoatMotion.waterSampleY(boat.getY(), boat.tickCount, this.mite$phase, i);
			if (!boat.level().getBlockState(BlockPos.containing(boat.getX(), sampleY, boat.getZ())).is(Blocks.WATER)) break;
			submergence += 1.0F / 10;
		}
		double y = motion.y + (submergence < 0.05F ? -(double)0.02F : (double)((submergence - 0.6F) * 0.01F));
		y *= 0.95F;
		y = Math.max(-(double)0.15F, Math.min((double)0.02F, y));
		LivingEntity rider = boat.getControllingPassenger();
		// The two native packet bits carry forward/brake input; they no longer animate visible oars.
		float forward = rider == null ? 0.0F : boat.getPaddleState(0) ? 1.0F : boat.getPaddleState(1) ? -1.0F : 0.0F;
		var horizontal = com.mite.content.MiteBoatMotion.propel(motion.x, motion.z, forward,
				rider == null ? 0.0F : rider.getYRot(), this.mite$acceleration);
		this.mite$acceleration = horizontal.acceleration();
		double x = horizontal.x(), z = horizontal.z();
		if (boat.onGround()) { x *= 0.5; y *= 0.5; z *= 0.5; }
		boat.setDeltaMovement(x, y, z);
	}
	@Inject(method = "controlBoat", at = @At("HEAD"), cancellable = true)
	private void mite$singleRiderInput(CallbackInfo ci) { ci.cancel(); }
	@Inject(method = "getPaddleSound", at = @At("HEAD"), cancellable = true)
	private void mite$noModernOarSound(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.sounds.SoundEvent> cir) {
		cir.setReturnValue(null);
	}
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
	private void mite$afterMoveDrag(AbstractBoat boat, MoverType type, Vec3 motion, Operation<Void> original) {
		original.call(boat, type, motion);
		if (!boat.horizontalCollision) boat.setDeltaMovement(boat.getDeltaMovement().multiply((double)0.99F, (double)0.95F, (double)0.99F));
		else if (boat instanceof com.mite.content.MiteBoatState state && state.mite$boatSpeedBeforeMove() > 0.3F
				&& !boat.level().isClientSide() && !boat.isRemoved()) {
			boat.playSound(com.mite.content.MiteSounds.R196_BOAT_BREAK, 0.8F, 0.8F + boat.level().getRandom().nextFloat() * 0.4F);
			boat.discard();
			com.mite.content.MiteBoatLifecycle.dropBrokenHull(boat);
		}
	}
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$emptyBoatDrag(CallbackInfo ci) {
		AbstractBoat boat = (AbstractBoat)(Object)this;
		if (boat.isLocalInstanceAuthoritative()) {
			boat.setXRot(0.0F);
			boat.setYRot(com.mite.content.MiteBoatMotion.heading(boat.getYRot(),
					this.mite$previousX - boat.getX(), this.mite$previousZ - boat.getZ()));
		}
		if (boat.getFirstPassenger() == null) boat.setDeltaMovement(boat.getDeltaMovement().multiply((double)0.95F, 1.0, (double)0.95F));
	}
}
