package com.mite.mixin.client;

import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adapt local keys to the native packet; R196BoatMotionMixin is the sole propulsion owner. */
@Mixin(AbstractBoat.class)
public abstract class R196BoatSingleOarMixin {
    /** sq:115-117 and bcw:295-296/773-779: remote boats interpolate packet's 3 + 5 ticks. */
    @org.spongepowered.asm.mixin.injection.ModifyConstant(method = "createInterpolationHandler",
            constant = @org.spongepowered.asm.mixin.injection.Constant(intValue = 3))
    private int mite$r196RemoteBoatSteps(int steps) { return steps + 5; }

    @Inject(method = "setInput", at = @At("TAIL"))
    private void mite$r196InputPacket(boolean left, boolean right, boolean forward, boolean back, CallbackInfo ci) {
        // R196 sq:263-273 uses only the signed forward input. A/D never drive separate oars.
        ((AbstractBoat) (Object) this).setPaddleState(forward && !back, back && !forward);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void mite$r196CollisionFeedback(CallbackInfo ci) {
        AbstractBoat boat = (AbstractBoat) (Object) this;
        if (!boat.level().isClientSide() || !boat.isLocalInstanceAuthoritative() || !boat.horizontalCollision
                || !(boat instanceof com.mite.content.MiteBoatState state) || state.mite$boatSpeedBeforeMove() <= 0.005F) return;
        if (state.mite$claimBoatBump(boat.level().getGameTime(), true)) {
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                    new com.mite.content.MiteBoatBumpPayload(boat.getId(), 1.5F * (float) state.mite$boatSpeedBeforeMove(), 0.8F));
        }
    }
}
