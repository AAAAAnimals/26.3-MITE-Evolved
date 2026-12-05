package com.mite.mixin.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.NowPlayingToast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The pause screen draws the music banner directly, bypassing ToastManager. */
@Mixin(NowPlayingToast.class)
public abstract class R196NoNowPlayingMixin {
    @Inject(method = "extractToast", at = @At("HEAD"), cancellable = true)
    private static void mite$hideMusicBanner(GuiGraphicsExtractor graphics, Font font, CallbackInfo ci) {
        ci.cancel();
    }
}
