package com.mite.mixin.client;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** uh:606-607: the server already broadcast the arrow pitch; skip the entire local sound/RNG branch. */
@Mixin(ClientPacketListener.class)
public class R196ArrowPickupSoundClientMixin {
	@Redirect(method = "handleTakeItemEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;isSilent()Z"))
	private boolean mite$skipArrowLocalSound(Entity pickedUp) {
		return pickedUp instanceof Arrow || pickedUp.isSilent();
	}
}
