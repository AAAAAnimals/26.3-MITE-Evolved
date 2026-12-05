package com.mite.mixin;

import com.mite.content.MiteAchievementGrant;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 工单 #38：R196 {@code uf:1250-1251}（玩家近战攻击伤害 ≥18 → {@code kp.E}(30) overkill）。
 *
 * <p>仅在**直接**伤害者为服务端玩家（近战；`source.getDirectEntity()`）时授予，排除玩家射出的弹射物。
 */
@Mixin(LivingEntity.class)
public abstract class MiteOverkillMixin {
	@Inject(method = "hurtServer", at = @At("HEAD"))
	private void mite$overkillAchievement(ServerLevel level, DamageSource source, float amount,
			CallbackInfoReturnable<Boolean> cir) {
		if (source.getDirectEntity() instanceof ServerPlayer attacker && attacker != (Object) this) {
			MiteAchievementGrant.onDealDamage(attacker, amount);
		}
	}
}
