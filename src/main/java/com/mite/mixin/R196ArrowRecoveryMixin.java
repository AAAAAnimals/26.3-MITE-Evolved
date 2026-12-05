package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteArrowRecovery;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.gamerules.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntity.class, priority = 800)
public class R196ArrowRecoveryMixin {
	// of:712-735: inspect the post-cooldown amount before armor. Wrap the calls,
	// not the base method body: Player.actuallyHurt does not call super.
	@WrapOperation(method = "hurtServer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V"), require = 2, allow = 2)
	private void mite$r196ArrowRecovery(LivingEntity self, ServerLevel level, DamageSource source, float damage,
			Operation<Void> original) {
		if (damage >= 1.0F && source.is(DamageTypes.ARROW)
				&& source.getDirectEntity() instanceof AbstractArrow arrow
				&& source.getEntity() instanceof Player shooter) {
			MiteArrowRecovery.tryAddArrow(self, arrow, shooter);
		}
		original.call(self, level, source, damage);
	}

	// of:886-893: contents follow ordinary loot but precede equipment. Mob
	// replacements that cancel before reaching super call the helper themselves.
	@Inject(method = "dropCustomDeathLoot", at = @At("HEAD"))
	private void mite$r196DropContainedItems(ServerLevel level, DamageSource source, boolean killedByPlayer,
			CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		// jv:893-926 never calls the base death loot routine for server players.
		if (self instanceof Player
				|| (self instanceof net.minecraft.world.entity.AgeableMob ageable && ageable.isBaby())
				|| !level.getGameRules().get(GameRules.MOB_DROPS)) {
			return;
		}
		MiteArrowRecovery.dropContainedItems(self, level);
	}
}
