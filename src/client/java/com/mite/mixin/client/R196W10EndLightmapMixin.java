package com.mite.mixin.client;

import com.mite.client.MiteW10EndLightmapState;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Upload bfe.h's exact 256 ARGB pixels; the host GPU color curve is bypassed in the End. */
@Mixin(Lightmap.class)
public abstract class R196W10EndLightmapMixin {
    @Shadow @Final private GpuTexture texture;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void mite$r196EndPixels(LightmapRenderState state, CallbackInfo ci) {
        int[] pixels = ((MiteW10EndLightmapState) state).mite$r196EndPixels();
        if (pixels == null) return;
        if (state.needsUpdate) {
            try (NativeImage image = new NativeImage(16, 16, false)) {
                for (int index = 0; index < 256; index++) image.setPixel(index % 16, index / 16, pixels[index]);
                RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, image);
            }
        }
        ci.cancel();
    }
}
