package com.mite.mixin;

import net.minecraft.world.entity.vehicle.minecart.MinecartChest;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 su.j_():17-19 returns 27. The sv base allocates 36 entries, but all active
 * inventory and loot loops use the virtual j_(), including chest-minecart loot RNG.
 */
@Mixin(MinecartChest.class)
public abstract class R196MinecartChestSlotsMixin {
	@Inject(method = "getContainerSize", at = @At("HEAD"), cancellable = true)
	private void mite$r196Slots(CallbackInfoReturnable<Integer> cir) {
		cir.setReturnValue(27); // canonical su.j_(), not the sv backing-array length
	}
}
