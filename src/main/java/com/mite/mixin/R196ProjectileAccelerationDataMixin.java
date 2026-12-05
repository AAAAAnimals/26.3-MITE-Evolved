package com.mite.mixin;

import com.mite.content.R196HurtingProjectileFlightMixinAccess;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.projectile.hurtingprojectile.Fireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Fireball.class, WitherSkull.class})
public abstract class R196ProjectileAccelerationDataMixin {
	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void mite$defineAcceleration(SynchedEntityData.Builder builder, CallbackInfo ci) {
		// Both overrides omit super.defineSynchedData in 26.3.
		((R196HurtingProjectileFlightMixinAccess) this).mite$defineAccelerationData(builder);
	}
}
