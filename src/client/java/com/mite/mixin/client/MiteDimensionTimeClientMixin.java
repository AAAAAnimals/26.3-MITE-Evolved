package com.mite.mixin.client;

import com.mite.client.MiteDimensionTimesClient;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.gen.Accessor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevent modern primary time packets from overwriting the current canonical dimension's age. */
@Mixin(ClientPacketListener.class)
public abstract class MiteDimensionTimeClientMixin {
    @Shadow private ClientLevel level;

    @ModifyArg(method = "handleSetTime", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;setTimeFromServer(J)V"), index = 0)
    private long mite$ownDimensionAge(long hostTime) {
        return MiteDimensionTimesClient.vanillaTime((ClientPacketListener) (Object) this, level, hostTime);
    }

    @Mixin(ClientClockManager.class)
    public interface HostClockTick {
        @Accessor("lastTickGameTime")
        long mite$getLastTickGameTime();
    }

    @Mixin(ClientLevel.class)
    public abstract static class LevelTime {
        /** ClientClockManager retains its own accepted host-age cursor across canonical dimension changes. */
        @ModifyArg(method = "tickTime", at = @At(value = "INVOKE",
                target = "Lnet/minecraft/client/ClientClockManager;tick(J)V"), index = 0)
        private long mite$oneHostClockTick(long ignoredCanonicalDimensionAge) {
            ClientClockManager clocks = ((ClientLevel) (Object) this).clockManager();
            return ((HostClockTick) (Object) clocks).mite$getLastTickGameTime() + 1L;
        }

        @Inject(method = "<init>", at = @At("TAIL"))
        private void mite$cachedDimensionAge(ClientPacketListener connection, ClientLevel.ClientLevelData data,
                ResourceKey<Level> dimension, Holder<DimensionType> type, int chunkRadius, int simulationDistance,
                LevelExtractor extractor, boolean debug, long biomeZoomSeed, int seaLevel, CallbackInfo ci) {
            MiteDimensionTimesClient.levelCreated((ClientLevel) (Object) this, connection);
        }
        @Inject(method = "tickTime", at = @At("TAIL"))
        private void mite$rememberLocalTick(CallbackInfo ci) {
            MiteDimensionTimesClient.afterLocalTick((ClientLevel) (Object) this);
        }
        @Inject(method = "setTimeFromServer", at = @At("TAIL"))
        private void mite$refreshAfterSet(CallbackInfo ci) {
            MiteDimensionTimesClient.afterTimeSet((ClientLevel) (Object) this);
        }
    }
}
