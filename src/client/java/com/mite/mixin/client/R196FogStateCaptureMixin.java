package com.mite.mixin.client;

import com.mite.client.MiteClientFogState;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Captures the per-frame fog snapshot at {@code FogRenderer.setupFog} HEAD.
 *
 * <p>Host: {@code reference/mc-26.3-src/net/minecraft/client/renderer/fog/FogRenderer.java:176-178}, called once per
 * frame from {@code GameRenderer.java:778-785}. Inside that method the sky colour runs first ({@code :184}) and the fog
 * distance afterwards ({@code :186-191}); both branches must read the same snapshot, which canonical
 * {@code bfe.java:1784-1800} gets for free because it computes colour and distance from one frame state.
 */
@Mixin(FogRenderer.class)
public abstract class R196FogStateCaptureMixin {

    /**
     * R196 bfe:1410-1505 never normalizes fog RGB for night vision; its potion
     * brightness is lightmap-only (bfe:609-623). Host FogRenderer:154-166 would
     * normalize Nether (0.2, 0.03, 0.03) to (1, 0.15, 0.15), a bright red wall.
     * Suppress that modern fog factor in every dimension; retain the lightmap and potion.
     */
    @Redirect(method = "computeFogColor", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;nightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"),
            require = 1)
    private float mite$r196NetherNightVisionFog(LivingEntity viewer, float partialTicks) {
        return 0.0F; // bfe:1400-1505: night vision never modifies fog in any dimension.
    }

    @Inject(method = "setupFog(Lnet/minecraft/client/Camera;ILnet/minecraft/client/DeltaTracker;FLnet/minecraft/client/multiplayer/ClientLevel;)Lnet/minecraft/client/renderer/fog/FogData;",
            at = @At("HEAD"))
    private void mite$r196CaptureFogState(Camera camera, int renderDistanceInChunks, DeltaTracker deltaTracker,
            float darkenWorldAmount, ClientLevel level, CallbackInfoReturnable<net.minecraft.client.renderer.fog.FogData> cir) {
        MiteClientFogState.capture(level, camera, renderDistanceInChunks, deltaTracker, darkenWorldAmount);
    }
}
