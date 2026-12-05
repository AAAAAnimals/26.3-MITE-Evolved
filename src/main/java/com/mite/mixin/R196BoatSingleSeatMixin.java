package com.mite.mixin;

import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A-366：R196 sq.java:425-434 船已有乘客(this.n!=null)即拒绝；nn 单乘客模型 ⇒ 容量 1。 */
@Mixin(AbstractBoat.class)
public abstract class R196BoatSingleSeatMixin {
	/** uf.a(null) -> of.l: original nearby block/water search, then hull-top fallback. */
	@Inject(method = "getDismountLocationForPassenger", at = @At("HEAD"), cancellable = true)
	private void mite$r196ExitOnHull(net.minecraft.world.entity.LivingEntity passenger,
			CallbackInfoReturnable<net.minecraft.world.phys.Vec3> cir) {
		AbstractBoat boat = (AbstractBoat) (Object) this;
		cir.setReturnValue(com.mite.content.MiteBoatDismount.findExit(boat, passenger));
	}
	/** sq:425-434: occupied boats pass through to item use; an empty boat mounts on the server. */
	@Inject(method = "interact", at = @At("HEAD"), cancellable = true)
	private void mite$r196Boarding(Player player, net.minecraft.world.InteractionHand hand,
			net.minecraft.world.phys.Vec3 location, CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
		AbstractBoat boat = (AbstractBoat) (Object) this;
		if (!boat.getPassengers().isEmpty()) cir.setReturnValue(net.minecraft.world.InteractionResult.PASS);
		else {
			if (!boat.level().isClientSide()) player.startRiding(boat, true, false);
			cir.setReturnValue(net.minecraft.world.InteractionResult.SUCCESS);
		}
	}
	@Inject(method = "getMaxPassengers", at = @At("HEAD"), cancellable = true)
	private void mite$r196SingleSeat(CallbackInfoReturnable<Integer> cir) {
		cir.setReturnValue(1);
	}

	/** sq.W:409-415: a single seat 0.4 along the hull X axis; rider yaw stays independent. */
	@Inject(method = "positionRider", at = @At("HEAD"), cancellable = true)
	private void mite$r196SeatPosition(Entity passenger, Entity.MoveFunction move, CallbackInfo ci) {
		AbstractBoat boat = (AbstractBoat) (Object) this;
		double angle = boat.getYRot() * Math.PI / 180.0;
		// sq.N=0.3 and sq.Y=-0.3 cancel; uf.X=N-0.5 puts player feet 0.5 below bbox.minY.
		move.accept(passenger, boat.getX() + Math.cos(angle) * 0.4,
				boat.getY() - (passenger instanceof Player ? 0.5 : 0.0), boat.getZ() + Math.sin(angle) * 0.4);
		ci.cancel();
	}

	@Inject(method = "onPassengerTurned", at = @At("HEAD"), cancellable = true)
	private void mite$r196FreeLook(Entity passenger, CallbackInfo ci) {
		// No modern 105-degree clamp: R196 propulsion follows the rider's freely chosen yaw.
		ci.cancel();
	}
}
