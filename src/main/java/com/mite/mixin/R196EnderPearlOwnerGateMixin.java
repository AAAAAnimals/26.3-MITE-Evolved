package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A-413/A-414: R196 us.java:27-41 teleports the owner only when {@code var3.q == this.q} (same world);
 * there is no sleeping or alive check and no cross-dimension pull. Modern isAllowedToTeleportOwner
 * (ThrownEnderpearl.java:152-157) adds !isSleeping and owner.canUsePortal(true) for other dimensions.
 * The connection gate (!var3.a.b) stays in the host via connection.isAcceptingMessages().
 * 未游戏验证。
 */
@Mixin(ThrownEnderpearl.class)
public abstract class R196EnderPearlOwnerGateMixin {
	@Inject(method = "isAllowedToTeleportOwner", at = @At("HEAD"), cancellable = true)
	private static void mite$r196SameWorldOnly(Entity owner, Level newLevel, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(owner.level() == newLevel);
	}
}
