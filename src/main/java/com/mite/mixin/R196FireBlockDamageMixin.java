package com.mite.mixin;

import com.mite.content.MiteFireBlockDamage;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 separates block-contact inFire damage from the periodic onFire damage.
 * Living entities retain host one-tick inFire contact; nonliving entities are gated to
 * the canonical {@code nn.java:1313-1317} cadence, and the gelatinous sphere keeps its
 * existing dedicated contact path. The periodic onFire path is untouched.
 */
@Mixin(Entity.class)
public abstract class R196FireBlockDamageMixin {

	/** The host BaseFireBlock lambda uses this wrapper; canonical sphere contact calls hurtServer directly. */
	@Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
	private void mite$suppressHostSphereContact(net.minecraft.world.damagesource.DamageSource source,
			float amount, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		if (!source.is(net.minecraft.world.damagesource.DamageTypes.IN_FIRE)) return;
		if (MiteFireBlockDamage.isSphereItem(self)) {
			ci.cancel();
			return;
		}
		// nn.e(int):1313-1317 gates nonliving inFire damage at ac % 10 == 0.
		if (!(self instanceof net.minecraft.world.entity.LivingEntity) && self.tickCount % 10 != 0) {
			ci.cancel();
		}
	}

	/** After the host positive-fire decrement, before movement, void removal, and shared fire flag. */
	@Inject(method = "baseTick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;checkBelowWorld()V"))
	private void mite$sphereContactBeforeMovement(CallbackInfo ci) {
		MiteFireBlockDamage.tickSphereItemContact((Entity) (Object) this);
	}

	@Inject(
		method = "baseTick",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;setRemainingFireTicks(I)V",
			shift = At.Shift.BEFORE
		)
	)
	private void mite$fireBlockContactDamage(CallbackInfo ci) {
		MiteFireBlockDamage.tickInFireDamage((Entity) (Object) this);
	}
}
