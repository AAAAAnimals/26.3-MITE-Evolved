package com.mite.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/**
 * R196 bfj.a():578-589: unchanged visible stack targets equip height 1, regardless
 * of attack progress. Modern FirstPersonHandsAndItems.tick instead cubes
 * LocalPlayer.getItemSwapScale(1), lowering the whole weapon during an attack.
 * Change only that height target input, leaving swap detection/interpolation intact.
 */
@Mixin(targets = "net.minecraft.client.player.FirstPersonHandsAndItems")
public class R196EquipHeightMixin {
	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
	private float mite$r196NoAttackEquipDip(float modernAttackScale) {
		return 1.0F;
	}
}
