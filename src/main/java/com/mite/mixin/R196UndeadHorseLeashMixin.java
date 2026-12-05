package com.mite.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.equine.ZombieHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** rs.bG:201-203 adds !isHorseUndead before the inherited leash eligibility. */
@Mixin(Mob.class)
public abstract class R196UndeadHorseLeashMixin {
	@Inject(method = "canBeLeashed", at = @At("HEAD"), cancellable = true)
	private void mite$undeadCannotBeLeashed(CallbackInfoReturnable<Boolean> cir) {
		if ((Object)this instanceof SkeletonHorse || (Object)this instanceof ZombieHorse) cir.setReturnValue(false);
	}
}
