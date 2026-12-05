package com.mite.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-418 (save half): R196 never writes in-flight pearls into the player file (hn.java:185-220).
 * Modern ServerPlayer.saveEnderPearls (ServerPlayer.java:485-499) is cancelled.
 */
@Mixin(ServerPlayer.class)
public abstract class R196EnderPearlLogoutSaveMixin {
	@Inject(method = "saveEnderPearls", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoPearlSave(ValueOutput output, CallbackInfo ci) {
		ci.cancel();
	}
}
