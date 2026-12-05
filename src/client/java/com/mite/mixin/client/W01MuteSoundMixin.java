package com.mite.mixin.client;

import com.mite.client.W01CommandSignalsClient;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** bln:140/188/272/313/342/371: mute gates new sounds and leaves existing sources intact. */
@Mixin(SoundEngine.class)
public class W01MuteSoundMixin {
	@Inject(method = "play", at = @At("HEAD"), cancellable = true)
	private void mite$r196Mute(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
		if (W01CommandSignalsClient.muted()) cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
	}
}
