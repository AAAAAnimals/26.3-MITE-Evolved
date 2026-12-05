package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mite.content.R196InfectionCallback;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.ConversionType;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** tw.a(of):252-265: locate, remove source, initialize receiver, then add receiver. */
@Mixin(Mob.class)
public abstract class R196InfectionOrderingMixin {
	private static final String CONVERT = "convertTo(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/ConversionParams;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/ConversionParams$AfterConversion;)Lnet/minecraft/world/entity/Mob;";

	@WrapOperation(method = CONVERT, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ConversionParams$AfterConversion;finalizeConversion(Lnet/minecraft/world/entity/Mob;)V"))
	private <T extends Mob> void mite$removeBeforeInitialization(ConversionParams.AfterConversion<T> callback,
			T receiver, Operation<Void> original) {
		if (callback instanceof R196InfectionCallback<?>) {
			((Mob) (Object) this).discard(); // tw:253, before all callback initialization at254.
		}
		original.call(callback, receiver);
	}

	@WrapOperation(method = CONVERT, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ConversionType;shouldDiscardAfterConversion()Z"))
	private boolean mite$alreadyRemoved(ConversionType type, Operation<Boolean> original,
			@Local(argsOnly = true) ConversionParams.AfterConversion<?> callback) {
		// Entity.setRemoved invokes levelCallback/onRemoval even on a second call; never remove twice.
		return callback instanceof R196InfectionCallback<?> ? false : original.call(type);
	}
}
