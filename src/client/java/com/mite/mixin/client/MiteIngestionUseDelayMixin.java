package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.client.MiteUseButtonDelay;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** R196 uf:2491 ingestion wait, enforced at the final client item-use dispatch. */
@Mixin(Minecraft.class)
public abstract class MiteIngestionUseDelayMixin {
	@org.spongepowered.asm.mixin.injection.Inject(method = "startUseItem", at = @At("HEAD"))
	private void mite$beginUseAttempt(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		MiteUseButtonDelay.beginUseAttempt();
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "startUseItem", at = @At("TAIL"))
	private void mite$endUseAttempt(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		MiteUseButtonDelay.endUseAttempt();
	}

	@WrapOperation(method = "startUseItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"))
	private InteractionResult mite$r196GateIngestionDuringWait(MultiPlayerGameMode gameMode, Player player,
			InteractionHand hand, Operation<InteractionResult> original) {
		ItemStack held = player.getItemInHand(hand);
		Consumable consumable = held.get(DataComponents.CONSUMABLE);
		if (consumable != null) {
			ItemUseAnimation animation = consumable.animation();
			if ((animation == ItemUseAnimation.EAT || animation == ItemUseAnimation.DRINK)
					&& consumable.canConsume(player, held) && !MiteUseButtonDelay.ingestionEnabled()) {
				MiteUseButtonDelay.markCooldownIngestionAttempt();
				return InteractionResult.CONSUME;
			}
		}
		return original.call(gameMode, player, hand);
	}
}
