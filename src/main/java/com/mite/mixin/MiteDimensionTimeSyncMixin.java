package com.mite.mixin;

import com.mite.content.MiteDimensionLevelData;
import com.mite.content.MiteDimensionTimesPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.ServerClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MinecraftServer.tickChildren:1079-1082: canonical snapshot precedes the first world tick. */
@Mixin(MinecraftServer.class)
public abstract class MiteDimensionTimeSyncMixin {
    @Inject(method = "forceGameTimeSynchronization", at = @At("HEAD"))
    private void mite$allDimensionAges(CallbackInfo ci) {
        MiteDimensionTimesPayload.sendAll((MinecraftServer) (Object) this);
    }

    /** Preserve the vanilla Primary age for unrelated dimensions, without altering clockUpdates. */
    @ModifyArg(method = "forceGameTimeSynchronization", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/game/ClientboundSetTimePacket;<init>(JLjava/util/Map;)V"), index = 0)
    private long mite$hostPrimaryPacketAge(long ignoredCanonicalOverworldAge) {
        return MiteDimensionLevelData.hostPrimaryTime((MinecraftServer) (Object) this);
    }

    /** hn:722-724: level information is sent on join, respawn and dimension transfer. */
    @Mixin(net.minecraft.server.players.PlayerList.class)
    public abstract static class LevelInfo {
        @Inject(method = "sendLevelInfo", at = @At(value = "INVOKE",
                target = "Lnet/minecraft/world/clock/ServerClockManager;createFullSyncPacket()Lnet/minecraft/network/protocol/game/ClientboundSetTimePacket;"))
        private void mite$levelAges(ServerPlayer player, ServerLevel level, CallbackInfo ci) {
            MiteDimensionTimesPayload.send(player);
        }
    }

    /** Host createFullSyncPacket/modifyClock share this private age getter; no clock field is changed. */
    @Mixin(ServerClockManager.class)
    public abstract static class HostClockAge {
        @Shadow private MinecraftServer server;

        @Inject(method = "getGameTime", at = @At("HEAD"), cancellable = true)
        private void mite$hostPrimaryAge(CallbackInfoReturnable<Long> cir) {
            cir.setReturnValue(MiteDimensionLevelData.hostPrimaryTime(server));
        }
    }
}
