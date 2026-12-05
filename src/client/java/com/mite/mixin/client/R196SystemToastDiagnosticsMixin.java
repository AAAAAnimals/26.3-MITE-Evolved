package com.mite.mixin.client;

import com.mite.MiteMod;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep operational diagnostics available after suppressing host popups. */
@Mixin(SystemToast.class)
public abstract class R196SystemToastDiagnosticsMixin {
    @Inject(method = "add", at = @At("HEAD"))
    private static void mite$logDiagnosticToast(ToastManager manager, SystemToastId id,
            Component title, Component message, CallbackInfo ci) {
        if (id == SystemToastId.WORLD_ACCESS_FAILURE || id == SystemToastId.CHUNK_LOAD_FAILURE
                || id == SystemToastId.CHUNK_SAVE_FAILURE || id == SystemToastId.LOW_DISK_SPACE
                || id == SystemToastId.PACK_LOAD_FAILURE || id == SystemToastId.PACK_COPY_FAILURE
                || id == SystemToastId.FILE_DROP_FAILURE) {
            MiteMod.LOGGER.warn("{}: {}", title.getString(), message == null ? "" : message.getString());
        }
    }
}
