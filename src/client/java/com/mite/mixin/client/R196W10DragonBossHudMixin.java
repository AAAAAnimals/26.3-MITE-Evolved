package com.mite.mixin.client;

import com.mite.client.MiteW10DragonBossHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** avj.d:848-868: consume one frame at the HUD boss-overlay drawing call. */
@Mixin(BossHealthOverlay.class)
public abstract class R196W10DragonBossHudMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void mite$r196Draw(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        MiteW10DragonBossHud.extract(graphics);
    }
}
