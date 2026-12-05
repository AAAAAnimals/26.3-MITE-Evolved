package com.mite.mixin.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.MusicToastDisplayState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.NowPlayingToast;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 achievement notices (awp) are drawn by MiteHud, not the host toast queue. */
@Mixin(ToastManager.class)
public abstract class R196NoModernToastMixin {
    @Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
    private void mite$hideModernToast(Toast toast, CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = {"initializeMusicToast", "setMusicToastDisplayState"}, at = @At("HEAD"), cancellable = true, require = 2)
    private void mite$hideMusicToast(MusicToastDisplayState state, CallbackInfo ci) {
        ci.cancel();
    }
}
