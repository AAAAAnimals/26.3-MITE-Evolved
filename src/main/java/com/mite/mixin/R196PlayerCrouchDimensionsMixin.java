package com.mite.mixin;

import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A423: ordinary R196 crouching keeps the player's 0.6F x 1.8F body.
 * Canonical uf.setSizeNormal (uf.java:635-636), nn sneak flag (2163-2168),
 * and server player jv.f (321-322) give the crouching eye height 1.3815F.
 * LivingEntity.getDimensions still applies the host scale after this return.
 * Swimming/pose fallback and non-player avatars are outside this change.
 */
@Mixin(Avatar.class)
public class R196PlayerCrouchDimensionsMixin {
    @Inject(
        method = "getDefaultDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;",
        at = @At("RETURN"),
        cancellable = true,
        require = 1,
        allow = 1
    )
    private void mite$r196PlayerCrouchDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        if ((Object) this instanceof Player && pose == Pose.CROUCHING) {
            EntityDimensions original = cir.getReturnValue();
            cir.setReturnValue(new EntityDimensions(
                0.6F, 1.8F, 1.3815F, original.attachments(), original.fixed()
            ));
        }
    }
}
