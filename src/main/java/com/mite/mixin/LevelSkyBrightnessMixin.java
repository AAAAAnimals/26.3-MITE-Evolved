package com.mite.mixin;

import com.mite.content.W07R196Light;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * abw.A/a:2158-2174,3267-3272: update both sky-dark fields at the host world's update point.
 * The provider angle and ls float lookup live in W07R196Light. Level.getThunderLevel already
 * multiplies thunder by rain, just like abw.h(1F); do not multiply it by rain a second time.
 * Non-overworld providers have constant angles and no stored sky light (aei.g:44).
 */
@Mixin(Level.class)
public class LevelSkyBrightnessMixin {
	@Inject(method = "updateSkyBrightness", at = @At("TAIL"))
	private void mite$r196SkyBrightness(CallbackInfo ci) {
		Level self = (Level) (Object) this;
		W07R196Light.updateSkyDarken(self);
		((LevelAccessor) (Object) self).mite$setSkyDarken(W07R196Light.skyDarken(self));
	}
}
