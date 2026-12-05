package com.mite.mixin;

import com.mite.content.MiteMoon;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** F-0126: R196 daytime queries are adjusted-time predicates even in The End. */
@Mixin(Level.class)
public abstract class W07R196DayNightMixin {
	@Inject(method = "isBrightOutside", at = @At("HEAD"), cancellable = true)
	private void mite$r196BrightOutside(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(MiteMoon.isDaytime((Level) (Object) this));
	}

	@Inject(method = "isDarkOutside", at = @At("HEAD"), cancellable = true)
	private void mite$r196DarkOutside(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(!MiteMoon.isDaytime((Level) (Object) this));
	}
}
