package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** atv:1348-1355: the bed screen follows inBed(), not conscious==sleeping. */
@Mixin(Gui.class)
public abstract class R196BedScreenMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;isSleeping()Z"))
    private boolean mite$physicalBedScreen(boolean sleeping) {
        var player = Minecraft.getInstance().player;
        return player != null && player.getSleepingPos().isPresent();
    }
}
