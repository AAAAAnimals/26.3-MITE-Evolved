package com.mite.mixin;

import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-408, R196 of.java:869-896: death never creates a wither rose. The host
 * LivingEntity.createWitherRose statically constructs Items.WITHER_ROSE, which bypasses
 * the removed-item lookup map.
 */
@Mixin(LivingEntity.class)
public abstract class R196WitherRoseRemovalMixin {
	@Inject(method = "createWitherRose", at = @At("HEAD"), cancellable = true)
	private void mite$legacyNoWitherRose(LivingEntity killer, CallbackInfo callback) {
		callback.cancel();
	}
}
