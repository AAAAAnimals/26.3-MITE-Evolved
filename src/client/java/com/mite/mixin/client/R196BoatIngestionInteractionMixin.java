package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** R196 sq.onEntityRightClicked: occupied boats fall through to the ingestion check. */
@Mixin(Minecraft.class)
public abstract class R196BoatIngestionInteractionMixin {
	@WrapOperation(method = "startUseItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;interact(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/EntityHitResult;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"))
	private InteractionResult mite$r196OccupiedBoatAllowsIngestion(MultiPlayerGameMode gameMode, Player player,
			Entity target, EntityHitResult hit, InteractionHand hand, Operation<InteractionResult> original) {
		if (target instanceof AbstractBoat boat && !boat.getPassengers().isEmpty()) {
			ItemStack held = player.getItemInHand(hand);
			Consumable consumable = held.get(net.minecraft.core.component.DataComponents.CONSUMABLE);
			if (consumable != null) {
				ItemUseAnimation animation = consumable.animation();
				if ((animation == ItemUseAnimation.EAT || animation == ItemUseAnimation.DRINK)
						&& consumable.canConsume(player, held)) {
					return InteractionResult.PASS;
				}
			}
		}
		return original.call(gameMode, player, target, hit, hand);
	}
}
