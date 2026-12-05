package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.components.debug.DebugEntryVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The launcher profile is an installation detail, not part of a world's identity. */
@Mixin(DebugEntryVersion.class)
public abstract class R196DebugVersionLabelMixin {
    @ModifyExpressionValue(method = "display", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;getLaunchedVersion()Ljava/lang/String;"))
    private String mite$displayVersion(String profile) {
        return "26.3-MITE-Evolved 0.1.0";
    }
}
