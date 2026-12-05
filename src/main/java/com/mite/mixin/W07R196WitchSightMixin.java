package com.mite.mixin;

import com.mite.content.W07R196WitchSightState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** nn.y:443-445; every real entity base update decrements once, including client updates. */
@Mixin(Entity.class)
public abstract class W07R196WitchSightMixin implements W07R196WitchSightState {
	@Unique private int mite$seenByBatCountdown;

	@Override public int mite$getSeenByBatCountdown() { return mite$seenByBatCountdown; }
	@Override public void mite$setSeenByBatCountdown(int ticks) { mite$seenByBatCountdown = ticks; }

	@Inject(method = "baseTick", at = @At("HEAD"))
	private void mite$decrementSeenByBatCountdown(CallbackInfo ci) {
		if (mite$seenByBatCountdown > 0) mite$seenByBatCountdown--;
	}
}
