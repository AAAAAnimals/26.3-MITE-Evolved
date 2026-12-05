package com.mite.mixin.client;

import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 avj:133-137 uses the ordinary crosshair, never modern debug XYZ axes. */
@Mixin(DebugScreenEntryList.class)
public abstract class R196CrosshairDebugMixin {
    @Inject(method = "isCurrentlyEnabled", at = @At("HEAD"), cancellable = true)
    private void mite$noThreeDimensionalCrosshair(Identifier location, CallbackInfoReturnable<Boolean> cir) {
        if (DebugScreenEntries.THREE_DIMENSIONAL_CROSSHAIR.equals(location)) cir.setReturnValue(false);
    }
}
