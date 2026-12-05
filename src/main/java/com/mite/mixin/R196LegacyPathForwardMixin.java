package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteLegacyPathMovement;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keep host speed state, but restore old-AI forward independently of navigation multiplier.
 * R196 on:201-204. WAIT, zero-distance and STRAFE remain owned by MoveControl.
 * Post-call correction also composes with BloodMoonSpeedMixin without double frenzy.
 */
@Mixin(MoveControl.class)
public abstract class R196LegacyPathForwardMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Mob;setSpeed(F)V", ordinal = 1))
    private void mite$legacyMoveToForward(Mob mob, float speed, Operation<Void> original) {
        original.call(mob, speed);
        if (MiteLegacyPathMovement.appliesTo(mob)) mob.setZza(MiteLegacyPathMovement.forward(mob));
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Mob;setSpeed(F)V", ordinal = 2))
    private void mite$legacyJumpingForward(Mob mob, float speed, Operation<Void> original) {
        original.call(mob, speed);
        if (MiteLegacyPathMovement.appliesTo(mob)) mob.setZza(MiteLegacyPathMovement.forward(mob));
    }
}
