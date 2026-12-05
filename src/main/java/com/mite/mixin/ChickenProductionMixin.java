package com.mite.mixin;

import net.minecraft.world.entity.animal.chicken.Chicken;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** rq.produceGoods owns egg production; suppress modern independent egg countdown. */
@Mixin(Chicken.class)
public class ChickenProductionMixin {
	@Shadow public int eggTime;
	@Inject(method = "aiStep", at = @At("HEAD"))
	private void mite$disableModernEggTimer(CallbackInfo ci) {
		eggTime = Integer.MAX_VALUE;
	}
}
