package com.mite.mixin;

import com.mite.content.W02FlintAndSteelInteraction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** uf:2460-2478: Flint's item interaction precedes the entity's own right-click handler. */
@Mixin(Player.class)
public abstract class W02FlintEntityInteractionMixin {
	@Inject(method = "interactOn", at = @At("HEAD"), cancellable = true)
	private void mite$flintBeforeEntity(Entity target, InteractionHand hand, Vec3 location,
			CallbackInfoReturnable<InteractionResult> cir) {
		Player player = (Player) (Object) this;
		if (player.getItemInHand(hand).is(Items.FLINT_AND_STEEL)) {
			cir.setReturnValue(W02FlintAndSteelInteraction.interactEntity(player, target, hand));
		}
	}
}
