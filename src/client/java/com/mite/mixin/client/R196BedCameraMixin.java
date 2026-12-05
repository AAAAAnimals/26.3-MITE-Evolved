package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** uf.inBed is physical bed occupancy, independent of the four consciousness states. */
@Mixin(Camera.class)
public abstract class R196BedCameraMixin {
    @Shadow private net.minecraft.world.entity.Entity entity;
    @Shadow private boolean detached;
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @org.spongepowered.asm.mixin.injection.Inject(method = "alignWithEntity", at = @At("HEAD"), cancellable = true)
    private void mite$canonicalBedView(float partialTicks,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (!(this.entity instanceof net.minecraft.world.entity.player.Player player)
                || player.getSleepingPos().isEmpty()) return;
        // bfe:315-338,394-399: bed rotation survives the paired player rotations;
        // camera Y = old eye Y - (N-1.62+1) - 0.3, with N=0.2F in bed.
        float translation = 0.2F - 1.62F;
        translation += 1.0F;
        double eyeY = net.minecraft.util.Mth.lerp(partialTicks, player.yo, player.getY()) + 0.2F;
        this.setPosition(net.minecraft.util.Mth.lerp(partialTicks, player.xo, player.getX()),
                eyeY - translation - 0.3F,
                net.minecraft.util.Mth.lerp(partialTicks, player.zo, player.getZ()));
        var direction = player.getBedOrientation();
        this.setRotation(direction == null ? player.getYRot() : direction.toYRot() - 180.0F, 0.0F);
        this.detached = false;
        ci.cancel();
    }

    @ModifyExpressionValue(method = {"alignWithEntity", "extractRenderState"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isSleeping()Z"))
    private boolean mite$inBedCamera(boolean sleeping) {
        return this.entity instanceof LivingEntity living && living.getSleepingPos().isPresent();
    }
}
