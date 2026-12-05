package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.mite.content.MiteMobAttack;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 tm:89-95,155-161: stun and vampiric run once after thorns. */
@Mixin(Mob.class)
public class R196MobMeleeExtrasMixin {
	@WrapOperation(method = "doHurtTarget", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean mite$captureHealthLoss(Entity target, ServerLevel level, DamageSource source, float damage,
			Operation<Boolean> original, @Share("mite$r196MeleeHealthLoss") LocalFloatRef loss) {
		float before = target instanceof LivingEntity living ? living.getHealth() : 0.0F;
		boolean hurt = original.call(target, level, source, damage);
		loss.set(target instanceof LivingEntity living ? Math.max(before - living.getHealth(), 0.0F) : 0.0F);
		return hurt;
	}

	// The host call lies on the accepted-hit path; this boolean is not the full R196 damage result.
	@Inject(method = "doHurtTarget", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;doPostAttackEffects(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
	private void mite$afterThorns(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> cir,
			@Share("mite$r196MeleeHealthLoss") LocalFloatRef loss) {
		MiteMobAttack.stunAndVampiric(level, (Mob) (Object) this, target, loss.get());
	}
}
