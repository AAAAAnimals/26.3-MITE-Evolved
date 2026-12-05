package com.mite.mixin;

import com.mite.content.MiteEntityIdentity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** of:584-595 and ni:95-117: consume the exact R196 biological identity in effect qualification and instant effects. */
@Mixin(LivingEntity.class)
public abstract class W07UndeadIdentityMixin {
	@Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
	private void mite$r196UndeadEffects(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
		if (!MiteEntityIdentity.isR196BiologicallyAlive((LivingEntity) (Object) this)
				&& (effect.is(MobEffects.REGENERATION) || effect.is(MobEffects.POISON) || effect.is(MobEffects.WITHER))) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "isInvertedHealAndHarm", at = @At("HEAD"), cancellable = true)
	private void mite$r196InstantEffectIdentity(CallbackInfoReturnable<Boolean> cir) {
		if (MiteEntityIdentity.isR196Undead((LivingEntity) (Object) this)) cir.setReturnValue(true);
	}
}
