package com.mite.mixin.client;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class R196ShowDeathScreenMixin {
    @Inject(method = "shouldShowDeathScreen", at = @At("HEAD"), cancellable = true)
    private void mite$showR196DeathScreen(CallbackInfoReturnable<Boolean> cir) {
        // atv:547-550 always opens avc on death. Both modern death paths consult this flag.
        cir.setReturnValue(true);
    }
}
