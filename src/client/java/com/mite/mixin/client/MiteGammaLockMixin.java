package com.mite.mixin.client;

import net.minecraft.client.OptionInstance;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Gamma is user-configurable: the lightmap read must preserve {@code Options.gamma} so the video slider works.
 * The identity redirect remains registered to preserve the baseline's mixin set.
 */
@Mixin(LightmapRenderStateExtractor.class)
public class MiteGammaLockMixin {
	@Redirect(
		method = "extract",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"), require = 1
	)
	private Object mite$gammaValue(OptionInstance<?> option) {
		// Preserve the exact value and type for every redirected option.
		return option.get();
	}
}
