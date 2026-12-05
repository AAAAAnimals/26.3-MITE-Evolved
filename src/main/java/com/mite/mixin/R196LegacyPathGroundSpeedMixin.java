package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mite.content.MiteLegacyPathMovement;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** R196 og:677 -> of:1822 fixed .1; of:1716-1724 friction compensation.
 * Only ground acceleration changes. Air, liquids, climbing impulses and attributes stay host-owned.
 */
@Mixin(LivingEntity.class)
public abstract class R196LegacyPathGroundSpeedMixin {
    @ModifyReturnValue(method = "getFrictionInfluencedSpeed", at = @At("RETURN"))
    private float mite$legacyGroundAcceleration(float original, float blockFriction) {
        LivingEntity self = (LivingEntity) (Object) this;
        return self.onGround() && MiteLegacyPathMovement.appliesTo(self)
                ? MiteLegacyPathMovement.groundAcceleration(blockFriction) : original;
    }
}
