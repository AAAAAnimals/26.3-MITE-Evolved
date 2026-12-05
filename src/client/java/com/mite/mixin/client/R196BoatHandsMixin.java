package com.mite.mixin.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** atv:1127-1226: riding/rowing never occupies the player's hands in R196. */
@Mixin(LocalPlayer.class)
public abstract class R196BoatHandsMixin {
	@Inject(method = "isHandsBusy", at = @At("HEAD"), cancellable = true)
	private void mite$r196FreeBoatHands(CallbackInfoReturnable<Boolean> cir) {
		if (((LocalPlayer) (Object) this).getVehicle() instanceof AbstractBoat) cir.setReturnValue(false);
	}
}
