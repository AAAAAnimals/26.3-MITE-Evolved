package com.mite.mixin.client;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** User-selected title; createTitle serves both window creation and later world/menu updates. */
@Mixin(Minecraft.class)
public abstract class MiteWindowTitleMixin {
    @Inject(method = "createTitle", at = @At("HEAD"), cancellable = true)
    private void mite$windowTitle(CallbackInfoReturnable<String> cir) {
        cir.setReturnValue("Minecraft Is Too Easy");
    }
}
