package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteReach;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MiteClientAttackReachMixin {
	@Shadow public HitResult hitResult;

	/** R196 atv:1082-1084/1192-1196: out of reach skips the hit, not the swing. */
	@WrapOperation(method = "startAttack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"), require = 1)
	private void mite$r196ClientMeleeGate(MultiPlayerGameMode mode, Player player, Entity target, Operation<Void> original) {
		if (this.hitResult instanceof EntityHitResult selected) {
			double reach = MiteReach.meleeReach(player, target, player.getMainHandItem());
			if (player.getEyePosition().distanceToSqr(selected.getLocation()) > reach * reach) {
				return;
			}
		}
		original.call(mode, player, target);
	}
}
