package com.mite.mixin;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** rs:689-698: normal horse armor opens its inventory; it is not equipped from the hand. */
@Mixin(net.minecraft.world.entity.animal.equine.AbstractHorse.class)
public abstract class R196HorseArmorInteractionMixin {
	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void mite$openArmorInventory(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if (!((Object)this instanceof Horse horse)) return;
		var stack = player.getItemInHand(hand);
		if (!horse.isEquippableInSlot(stack, EquipmentSlot.BODY)) return;
		if (horse.isTamed()) horse.openCustomInventoryScreen(player);
		else if (!horse.level().isClientSide()) horse.makeMad();
		cir.setReturnValue(InteractionResult.SUCCESS);
	}
}
