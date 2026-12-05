package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

/** Predict the R196 server exit locally instead of remaining in the lowered seat until correction. */
@Mixin(LocalPlayer.class)
public abstract class R196BoatDismountClientMixin {
	@WrapMethod(method = "removeVehicle")
	private void mite$matchServerBoatExit(Operation<Void> original) {
		LocalPlayer player = (LocalPlayer) (Object) this;
		Vec3 exit = player.getVehicle() instanceof AbstractBoat boat
				? boat.getDismountLocationForPassenger(player) : null;
		original.call();
		if (exit != null && player.getVehicle() == null && !player.isRemoved()) {
			player.snapTo(exit.x, exit.y, exit.z, player.getYRot(), player.getXRot());
		}
	}
}
