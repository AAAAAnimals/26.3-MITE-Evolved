package com.mite.mixin;

import com.mite.content.MiteAchievementGrant;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #38：R196 击杀授予（canonical {@code tj:33} ghast、{@code tr:134} snipeSkeleton）。
 */
@Mixin(LivingEntity.class)
public abstract class MiteKillAchievementMixin {
	@Inject(method = "die", at = @At("HEAD"))
	private void mite$killAchievement(DamageSource source, CallbackInfo ci) {
		if (source.getEntity() instanceof ServerPlayer player) {
			MiteAchievementGrant.onKill(player, (LivingEntity) (Object) this, source);
		}
	}
}
