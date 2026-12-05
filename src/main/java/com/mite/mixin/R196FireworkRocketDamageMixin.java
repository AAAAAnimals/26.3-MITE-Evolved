package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Suppresses only the modern rocket's extra explosion damage request. */
@Mixin(FireworkRocketEntity.class)
public abstract class R196FireworkRocketDamageMixin {
	@Inject(method = "dealExplosionDamage(Lnet/minecraft/server/level/ServerLevel;)V", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
	private void mite$r196NoExplosionDamageRequest(ServerLevel level, CallbackInfo ci) {
		ci.cancel();
	}
}
