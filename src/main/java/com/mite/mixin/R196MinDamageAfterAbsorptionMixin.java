package com.mite.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * R196 of:735-746/760-762: debit absorption with the unclamped remainder,
 * then apply the positive-damage minimum. LivingEntity's second debit and
 * Player's absence of that debit match the canonical nonplayer/player split.
 */
@Mixin({LivingEntity.class, Player.class})
public class R196MinDamageAfterAbsorptionMixin {
	@ModifyVariable(method = "actuallyHurt", argsOnly = true, ordinal = 0,
			at = @At(value = "INVOKE", ordinal = 0,
					target = "setAbsorptionAmount(F)V",
					shift = At.Shift.AFTER))
	private float mite$minOneAfterAbsorption(float remainder, @Local(index = 4) float originalDamage) {
		return originalDamage > 0.0F && remainder < 1.0F ? 1.0F : remainder;
	}
}
