package com.mite.mixin.client;

import com.mite.client.MiteUseButtonDelay;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

/** A rejected ingestion attempt is consumed for input routing but must not animate a fresh use swing. */
@Mixin(LivingEntity.class)
public abstract class MiteIngestionCooldownSwingMixin {
	@Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z", at = @At("HEAD"), cancellable = true)
	private void mite$noCooldownIngestionSwing(InteractionHand hand, SwingAnimation animation,
			boolean resetAttackStrength,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof LocalPlayer && MiteUseButtonDelay.suppressCooldownIngestionSwing()) {
			MiteUseButtonDelay.endUseAttempt();
			cir.setReturnValue(false);
		}
	}
}
