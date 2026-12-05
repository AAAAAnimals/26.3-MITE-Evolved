package com.mite.mixin;

import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * A-412: R196 ur.java:20-31 hatches chicks with setGrowingAgeToNewborn(), nk.java:47-53 = -64000.
 * Modern ThrownEgg.onHit:79 writes setAge(-24000) directly, bypassing R196NewbornAgeMixin.
 * 未游戏验证。
 */
@Mixin(ThrownEgg.class)
public abstract class R196ThrownEggNewbornMixin {
	@ModifyArg(method = "onHit", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/chicken/Chicken;setAge(I)V"))
	private int mite$r196NewbornAge(int age) {
		return -64000;
	}
}
