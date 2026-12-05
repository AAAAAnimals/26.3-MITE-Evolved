package com.mite.mixin;

import com.mite.content.MiteLivestock;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.tags.FluidTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 rq.be():184-188: roll for feather loss only after an actual ground jump. */
@Mixin(LivingEntity.class)
public class LivestockTickMixin {
	@Inject(method = "jumpFromGround", at = @At("TAIL"))
	private void mite$afterJump(CallbackInfo ci) {
		if ((Object) this instanceof Chicken chicken && !chicken.isBaby()
				&& chicken.getRandom().nextInt(40) == 0
				&& !chicken.isEyeInFluid(FluidTags.WATER)) {
			((MiteLivestock) chicken).mite$tryDropFeather(true);
		}
	}
}
