package com.mite.mixin;

import com.mite.food.MiteFallDamage;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 坠落伤害（{@code of.b(float):1032-1113}）取代现代 {@code LivingEntity.causeFallDamage}。
 * 仅服务端接管；公式/缓冲/蜘蛛减免/玻璃·雪破坏见 {@link MiteFallDamage#applyR196}。
 */
@Mixin(LivingEntity.class)
public class LivingEntityFallDamageMixin {
	@Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
	private void mite$r196FallDamage(double fallDistance, float damageModifier, DamageSource damageSource,
			CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity) (Object) this;

		if (self.level() instanceof ServerLevel server) {
			cir.setReturnValue(MiteFallDamage.applyR196(self, server, fallDistance, damageSource));
		}
	}
}
