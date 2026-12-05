package com.mite.mixin.client;

import com.mite.client.MiteSkyColor;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the attribute driven modern sky colour with the R196 biome temperature sky colour. */
@Mixin(SkyRenderer.class)
public abstract class R196SkyColorMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void mite$canonicalSkyColor(ClientLevel level, float partialTicks, Camera camera,
                                        SkyRenderState state, CallbackInfo ci) {
        Vec3 position = camera.position();
        BlockPos pos = BlockPos.containing(position.x, position.y, position.z);
        if (!MiteSkyColor.appliesTo(level, pos)) {
            return;
        }
        float brightness = (Float) camera.attributeProbe().getValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_LIGHT_FACTOR, partialTicks);
        int color = MiteSkyColor.color(level, pos, partialTicks, brightness);
        state.skyColor = new Vector3f(ARGB.red(color) / 255.0F, ARGB.green(color) / 255.0F, ARGB.blue(color) / 255.0F);
        Vector4f twilight = com.mite.client.MiteTwilightColor.color(level, state.sunAngle, partialTicks);
        // aei.a returns null outside twilight; modern SkyRenderer reads w() before drawing.
        state.sunriseAndSunsetColor = twilight == null ? new Vector4f(0.0F, 0.0F, 0.0F, 0.0F) : twilight;
    }
}
