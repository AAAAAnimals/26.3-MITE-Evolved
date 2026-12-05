package com.mite.mixin;

import net.minecraft.world.entity.monster.Ghast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** tj.getSoundVolume:189: ambient, hurt and death volume is 10. */
@Mixin(Ghast.class)
public abstract class R196GhastSoundMixin {
    @Inject(method = "getSoundVolume", at = @At("HEAD"), cancellable = true)
    private void mite$r196Volume(CallbackInfoReturnable<Float> cir) { cir.setReturnValue(10.0F); }
}
