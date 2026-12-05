package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mite.content.MiteEnchantments;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import com.mite.content.MiteR196Math;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** uf:1193-1199,1235-1239; raw enchantment level is captured before damage submission. */
@Mixin(Player.class)
public class R196PlayerExtraKnockbackMixin {
	@Unique private Entity mite$extraKnockbackTarget;
	@Unique private int mite$rawExtraKnockback;

	@WrapMethod(method = "attack")
	private void mite$captureRawKnockback(Entity target, Operation<Void> original) {
		Player self = (Player) (Object) this;
		Entity previousTarget = this.mite$extraKnockbackTarget;
		int previousAmount = this.mite$rawExtraKnockback;
		this.mite$extraKnockbackTarget = target;
		this.mite$rawExtraKnockback = target instanceof LivingEntity
				? MiteEnchantments.itemLevel(self.getMainHandItem(), "minecraft:knockback") : 0;
		if (self.isSprinting()) this.mite$rawExtraKnockback++;
		try {
			original.call(target);
		} finally {
			this.mite$extraKnockbackTarget = previousTarget;
			this.mite$rawExtraKnockback = previousAmount;
		}
	}

	@Inject(method = "causeExtraKnockback", at = @At("HEAD"), cancellable = true)
	private void mite$r196ExtraKnockback(Entity target, float modernAmount, Vec3 oldMovement,
			DamageSource damageSource, float damage, boolean comesFromEffect, CallbackInfo ci) {
		if (this.mite$extraKnockbackTarget != target) return;
		Player self = (Player) (Object) this;
		int knockback = this.mite$rawExtraKnockback;
		if (knockback > 0) {
			float angle = self.getYRot() * (float) Math.PI / 180.0F;
			target.push(-MiteR196Math.sin(angle) * knockback * 0.5F, 0.1,
					MiteR196Math.cos(angle) * knockback * 0.5F);
			self.setDeltaMovement(self.getDeltaMovement().multiply(0.6, 1.0, 0.6));
			self.setSprinting(false);
		}
		// Keep the host's already placed post-hurt motion packet/old-velocity restoration.
		if (target instanceof ServerPlayer player && target.syncVelocity) {
			player.connection.send(new ClientboundSetEntityMotionPacket(target));
			target.syncVelocity = false;
			target.setDeltaMovement(oldMovement);
		}
		ci.cancel();
	}
}
