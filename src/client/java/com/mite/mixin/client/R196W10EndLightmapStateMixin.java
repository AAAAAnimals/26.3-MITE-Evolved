package com.mite.mixin.client;

import com.mite.client.MiteW10EndLightmapState;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LightmapRenderState.class)
public abstract class R196W10EndLightmapStateMixin implements MiteW10EndLightmapState {
    @Unique private int[] mite$endPixels;

    @Override public int[] mite$r196EndPixels() { return mite$endPixels; }
    @Override public void mite$r196EndPixels(int[] pixels) { mite$endPixels = pixels; }
}
