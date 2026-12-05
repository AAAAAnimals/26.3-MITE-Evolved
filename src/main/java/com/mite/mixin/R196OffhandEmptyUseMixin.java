package com.mite.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A-102: R196 uf.java:2431-2442 only skips block activation when the player is
 * sneaking AND the main hand holds something. The modern host also treats an
 * occupied offhand as "something in our hands", which suppresses the empty-hand
 * berry harvest. Ignore the offhand so a sneaking empty main hand still activates.
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class R196OffhandEmptyUseMixin {
	@Redirect(method = "useItemOn", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;isSecondaryUseActive()Z"))
	private boolean mite$r196MainHandOnly(net.minecraft.server.level.ServerPlayer player) {
		return player.isSecondaryUseActive() && !player.getMainHandItem().isEmpty();
	}
}
