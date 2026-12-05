package com.mite.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A-417: R196 uq.java:122-218 / us.java:1-49 never keeps chunks loaded for an in-flight pearl.
 * Modern ThrownEnderpearl.tick:161-184 calls registerAndUpdateEnderPearlTicket, which adds a radius-2
 * ENDER_PEARL ticket (ServerPlayer.java:2303-2316). Returning 0 without placing the ticket removes
 * that extra simulation; the pearl still flies wherever chunks are already loaded.
 * 未游戏验证。
 */
@Mixin(ServerPlayer.class)
public abstract class R196EnderPearlTicketMixin {
	@Inject(method = "registerAndUpdateEnderPearlTicket", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoPearlTicket(ThrownEnderpearl enderpearl, CallbackInfoReturnable<Long> cir) {
		cir.setReturnValue(0L);
	}
}
