package com.mite.mixin.client;

import com.mite.client.MitePickupPlacementDelay;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 picked_up_held_item signal: suppress accidental block placement briefly. */
@Mixin(MultiPlayerGameMode.class)
public abstract class MitePickupPlacementGateMixin {
	@Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
	private void mite$r196PickupPlacementGate(LocalPlayer player, InteractionHand hand,
			net.minecraft.world.phys.BlockHitResult hitResult,
			CallbackInfoReturnable<InteractionResult> cir) {
		if (MitePickupPlacementDelay.blocksBlockPlacement()
				&& player.getItemInHand(hand).getItem() instanceof BlockItem) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
