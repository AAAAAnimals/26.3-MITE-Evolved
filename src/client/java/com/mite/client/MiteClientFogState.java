package com.mite.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * Per-frame fog snapshot shared by the sky-colour and fog-distance branches.
 *
 * <p>Canonical {@code bfe.java:1784-1800} (R196 frame renderer) computes the sky colour first and the fog distance
 * second from the same frame state; the port previously let each branch read {@code ClientLevel}/{@code Camera}
 * independently, which can straddle a client tick. {@code R196FogStateCaptureMixin} fills this snapshot once per frame
 * at {@code FogRenderer.setupFog} HEAD — host {@code reference/mc-26.3-src/net/minecraft/client/renderer/fog/
 * FogRenderer.java:176-178}, invoked once per frame from {@code GameRenderer.java:778-785} — before the colour
 * ({@code :184}) and distance ({@code :186-191}) work, so both branches observe identical values.
 *
 * <p>{@code doesXzShowFog} mirrors canonical {@code aej.java:47-49}: the overworld fog distance only applies when the
 * viewer eye is below y=128.
 */
public final class MiteClientFogState {

    private static ResourceKey<Level> dimension = Level.OVERWORLD;
    private static long gameTime;
    private static float partialTicks;
    private static int renderDistanceChunks;
    private static float renderDistanceBlocks;
    private static double eyeY;
    private static boolean doesXzShowFog;
    private static float darkenWorldAmount;

    private MiteClientFogState() {
    }

    /**
     * Fills the snapshot for the current frame. Argument order matches
     * {@code FogRenderer.setupFog(Camera, int, DeltaTracker, float, ClientLevel)} so the mixin body stays one line.
     */
    public static void capture(ClientLevel level, Camera camera, int renderDistanceInChunks,
            DeltaTracker deltaTracker, float darkenWorldAmountIn) {
        dimension = level == null ? Level.OVERWORLD : level.dimension();
        gameTime = level == null ? 0L : level.getGameTime();
        partialTicks = deltaTracker == null ? 0.0F : deltaTracker.getGameTimeDeltaPartialTick(false);
        MiteClientFogState.renderDistanceChunks = renderDistanceInChunks;
        renderDistanceBlocks = renderDistanceInChunks * 16.0F;
        Entity entity = camera == null ? null : camera.entity();
        eyeY = entity == null ? (camera == null ? 0.0D : camera.position().y) : entity.getEyeY();
        doesXzShowFog = Mth.floor(eyeY) < 128;
        darkenWorldAmount = darkenWorldAmountIn;
    }

    /** Called when no level is being rendered so stale values from the previous world cannot leak. */
    public static void clear() {
        dimension = Level.OVERWORLD;
        gameTime = 0L;
        partialTicks = 0.0F;
        renderDistanceChunks = 0;
        renderDistanceBlocks = 0.0F;
        eyeY = 0.0D;
        doesXzShowFog = false;
        darkenWorldAmount = 0.0F;
    }

    public static ResourceKey<Level> dimension() {
        return dimension;
    }

    public static long gameTime() {
        return gameTime;
    }

    public static float partialTicks() {
        return partialTicks;
    }

    public static int renderDistanceChunks() {
        return renderDistanceChunks;
    }

    public static float renderDistanceBlocks() {
        return renderDistanceBlocks;
    }

    public static double eyeY() {
        return eyeY;
    }

    public static boolean doesXzShowFog() {
        return doesXzShowFog;
    }

    public static float darkenWorldAmount() {
        return darkenWorldAmount;
    }
}
