package com.mite.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueInput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-418 (restore half): R196 never respawns a pearl from player data on rejoin. Modern
 * ServerPlayer.loadAndSpawnEnderPearls (ServerPlayer.java:501-515) rebuilds the saved pearls.
 * 未游戏验证。
 */
@Mixin(ServerPlayer.class)
public abstract class R196EnderPearlLogoutRestoreMixin {
	@Inject(method = "loadAndSpawnEnderPearls", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoPearlRestore(ValueInput playerInput, CallbackInfo ci) {
		ci.cancel();
	}
}
