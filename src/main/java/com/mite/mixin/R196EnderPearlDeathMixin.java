package com.mite.mixin;

import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/**
 * A-415: R196 us.java:1-49 / uq.java:122-180 never discards an in-flight pearl because the owner died.
 * Modern ThrownEnderpearl.tick:161-171 discards before super.tick() when the owner is a dead
 * ServerPlayer and ENDER_PEARLS_VANISH_ON_DEATH is on (default). The only discard() call in tick is
 * that death gate, so wrapping it restores the legacy flight.
 * 未游戏验证。
 */
@Mixin(ThrownEnderpearl.class)
public abstract class R196EnderPearlDeathMixin {
	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/throwableitemprojectile/ThrownEnderpearl;discard()V"))
	private void mite$r196NoDeathDiscard(ThrownEnderpearl self, Operation<Void> original) { }
}
