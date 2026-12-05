package com.mite.mixin;

import com.mite.content.R196PushOutOfBlocks;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 ss.l_ push-out call before the ItemEntity movement step.
 *
 * <p>The helper owns the server/tick-age/collision guards and preserves the
 * canonical position and velocity update when it succeeds.
 */
@Mixin(ItemEntity.class)
public abstract class R196ItemEntityPushOutMixin {
	@Inject(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/item/ItemEntity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",
			shift = At.Shift.BEFORE))
	private void mite$r196PushOutBeforeMove(CallbackInfo ci) {
		R196PushOutOfBlocks.push((Entity) (Object) this);
	}
}
