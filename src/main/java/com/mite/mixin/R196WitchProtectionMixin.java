package com.mite.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Witch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** tv:227-228 uses ten fixed natural-defense points, already included by LivingEntityArmorMixin. */
@Mixin(Witch.class)
public class R196WitchProtectionMixin {
	@Inject(method = "getDamageAfterMagicAbsorb", at = @At("HEAD"), cancellable = true)
	private void mite$noModernWitchPercent(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(damage);
	}
}
