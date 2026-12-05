package com.mite.mixin;

import com.mite.content.MiteR196Projectile;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** uj:205-220; motion uses the existing R196HurtingProjectileFlightMixin, never a second inertia hook. */
@Mixin(LargeFireball.class)
// 已注册但无调用方：mite$initializeGhastShot 全工程无引用，mite$ghastLaunch 恒 false，行为等同未注册。
// 保留注册以免改动基线 delta；不要在此加第二套惯性钩子。
public abstract class R196GhastFireballMotionMixin {
    public interface GhastLaunch { void mite$initializeGhastShot(int power, Vec3 acceleration); }
    @Shadow private int explosionPower;
    @Unique private boolean mite$ghastLaunch;
    public void mite$initializeGhastShot(int power, Vec3 acceleration) {
        this.explosionPower = power;
        this.mite$ghastLaunch = true;
        ((MiteR196Projectile) this).mite$setR196Acceleration(acceleration);
        ((LargeFireball) (Object) this).setDeltaMovement(Vec3.ZERO);
    }
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void mite$saveGhastAcceleration(ValueOutput output, CallbackInfo ci) {
        if (!this.mite$ghastLaunch) return;
        Vec3 acceleration = ((MiteR196Projectile) this).mite$r196Acceleration();
        output.putBoolean("miteGhastLaunch", true);
        output.putDouble("miteGhastAccelerationX", acceleration.x);
        output.putDouble("miteGhastAccelerationY", acceleration.y);
        output.putDouble("miteGhastAccelerationZ", acceleration.z);
    }
    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mite$readGhastAcceleration(ValueInput input, CallbackInfo ci) {
        this.mite$ghastLaunch = input.getBooleanOr("miteGhastLaunch", false);
        if (this.mite$ghastLaunch) ((MiteR196Projectile) this).mite$setR196Acceleration(new Vec3(
                input.getDoubleOr("miteGhastAccelerationX", 0.0), input.getDoubleOr("miteGhastAccelerationY", 0.0),
                input.getDoubleOr("miteGhastAccelerationZ", 0.0)));
    }
}
