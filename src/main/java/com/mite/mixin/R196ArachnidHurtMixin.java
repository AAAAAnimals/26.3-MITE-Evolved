package com.mite.mixin;

import com.mite.content.MiteArachnidAi;
import com.mite.content.MiteArachnidLegacyAiGoal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AI-A01/A15：蛛形纲受击 → R196 {@code of.attackEntityFrom:824-833}（setLastHarmingEntity + considerFleeing）
 * 与 {@code tm.attackEntityFrom:23-37}（{@code j = damage.getResponsibleEntity()}）交给旧 AI goal。
 * 替代被摘除的现代 HurtByTargetGoal。
 */
@Mixin(LivingEntity.class)
public abstract class R196ArachnidHurtMixin {
	@Inject(method = "hurtServer", at = @At("RETURN"))
	private void mite$arachnidHurt(ServerLevel level, DamageSource source, float amount,
			CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() || !((Object) this instanceof MiteArachnidAi ai)) {
			return;
		}
		MiteArachnidLegacyAiGoal goal = ai.mite$arachnidAi();
		if (goal != null) {
			goal.onHurt(source.getEntity()); // nc.getResponsibleEntity():51-54 = 归属实体
		}
	}
}
