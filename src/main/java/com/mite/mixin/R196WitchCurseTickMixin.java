package com.mite.mixin;

import com.mite.content.W07R196GoalSupport;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Witch;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** og.l_:199 clears rg's two caches before super; curse RNG belongs solely to re.a:106. */
@Mixin(Mob.class)
public abstract class R196WitchCurseTickMixin {
	@Shadow private LivingEntity target;
	@Inject(method = "tick", at = @At("HEAD"))
	private void mite$clearCanonicalSensing(CallbackInfo ci) {
		W07R196GoalSupport.clearVisionCache((Mob) (Object) this);
	}

	/** og.m:85-94 has only the removed-target gate, without host asValidTarget's filters. */
	@Inject(method = "getTarget", at = @At("HEAD"), cancellable = true)
	private void mite$getWitchTarget(CallbackInfoReturnable<LivingEntity> cir) {
		if (!((Object) this instanceof Witch)) return;
		if (target != null && target.isRemoved()) target = null;
		cir.setReturnValue(target);
	}

	/** External setTarget feeds qy.AI_retarget; goal-internal d(target) is suppressed by the caller. */
	@Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
	private void mite$trackExternalWitchTarget(LivingEntity requested, CallbackInfo ci) {
		if (!((Object) this instanceof Witch)) return;
		LivingEntity canonicalTarget = requested != null && requested.isRemoved() ? null : requested;
		W07R196GoalSupport.noteExternalWitchTarget((Mob) (Object) this, canonicalTarget);
		target = canonicalTarget;
		ci.cancel();
	}
}
