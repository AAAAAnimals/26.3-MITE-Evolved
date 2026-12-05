package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Player.class)
public abstract class R196PlayerDifficultyDamageMixin {
	@WrapOperation(method = "hurtServer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/damagesource/DamageSource;scalesWithDifficulty()Z"))
	private boolean mite$skipModernHardScaling(DamageSource source, Operation<Boolean> original, ServerLevel level) {
		// Normal already has no multiplier. Preserve the host's Peaceful immunity and Easy reduction.
		return original.call(source) && level.getDifficulty() != Difficulty.HARD;
	}

	@ModifyArg(method = "hurtServer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Avatar;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"), index = 2)
	private float mite$r196ExplosionDamage(ServerLevel level, DamageSource source, float damage) {
		// uf.attackEntityFrom:1076-1080 scales explosions only, before LivingEntity armor/resistance.
		return source.is(DamageTypeTags.IS_EXPLOSION) ? damage * 1.5F : damage;
	}
}
