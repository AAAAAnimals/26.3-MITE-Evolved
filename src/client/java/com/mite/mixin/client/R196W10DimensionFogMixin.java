package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.client.MiteClientFogState;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** R196 WorldProviderUnderworld.getFogColor and ael.getFogColor, provider RGB only. */
@Mixin(AtmosphericFogEnvironment.class)
public abstract class R196W10DimensionFogMixin {
    @ModifyExpressionValue(method = "getBaseColor", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/attribute/EnvironmentAttributeProbe;getValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;F)Ljava/lang/Object;",
            ordinal = 0))
    private Object mite$r196ProviderFog(Object original, ClientLevel level, Camera camera,
            int renderDistance, float partialTicks) {
        // abw.I:5190-5192 requires this dimension's total time, not a moon-phase/day-time clock.
        // F-0101 supplies this ClientLevel's persisted/synchronized dimension clock; retain Java signed day math.
        // Values come from the per-frame snapshot (R196FogStateCaptureMixin) so colour and distance branches
        // cannot straddle a client tick (canonical bfe.java:1784-1800 uses one frame state).
        // 2026-11-11 OPT-09: ResourceKey constant compare instead of a per-frame toString().
        if (com.mite.content.MitePortalContract.UNDERWORLD_KEY.equals(MiteClientFogState.dimension())) {
            int day = (int) ((MiteClientFogState.gameTime() + 6000L) / 24000L) + 1;
            int dayOfCycle = day % 32;
            int distanceFromPeak = Math.abs(dayOfCycle - 16);
            float gray = distanceFromPeak * 0.004F;
            // V().a(...) is a Vec3Pool allocation, not multiplication by the previous fog.
            return new Vector3f(gray, gray, gray);
        }
        if (MiteClientFogState.dimension() == net.minecraft.world.level.Level.END) {
            int rgb = 10518688;
            float red = (rgb >> 16 & 255) / 255.0F;
            float green = (rgb >> 8 & 255) / 255.0F;
            float blue = (rgb & 255) / 255.0F;
            red *= 0.15F;
            green *= 0.15F;
            blue *= 0.15F;
            return new Vector3f(red, green, blue);
        }
        return original;
    }
}
