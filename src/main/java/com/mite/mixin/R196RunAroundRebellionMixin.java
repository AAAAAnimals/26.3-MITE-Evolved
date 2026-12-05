package com.mite.mixin;

import com.mite.content.R196HorseRidingRebellion;

import net.minecraft.world.entity.ai.goal.RunAroundLikeCrazyGoal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A-364：qq.java:53-54 驯马失败 temper+5 之后立即置拒骑 4000。 */
@Mixin(RunAroundLikeCrazyGoal.class)
public abstract class R196RunAroundRebellionMixin {
	@Shadow @Final private AbstractHorse horse;

	@Inject(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;modifyTemper(I)I", shift = At.Shift.AFTER))
	private void mite$r196RidingRebellion(CallbackInfo ci) {
		if (this.horse instanceof R196HorseRidingRebellion rebellion) {
			rebellion.mite$setRebelliousForRiding(4000);
		}
	}
}
