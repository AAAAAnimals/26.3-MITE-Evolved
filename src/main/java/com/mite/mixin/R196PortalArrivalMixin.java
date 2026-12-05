package com.mite.mixin;

import com.mite.content.MitePortalGrace;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 bdi:50-54 -> ka:1068-1069, using the host's destination-loaded acknowledgement. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class R196PortalArrivalMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handleAcceptPlayerLoad", at = @At("TAIL"))
    private void mite$confirmPortalArrival(ServerboundPlayerLoadedPacket packet, CallbackInfo ci) {
        // TAIL follows the host's server-thread check; a teleport-position ACK alone is too early.
        ((MitePortalGrace) this.player).mite$confirmPortalArrival();
    }
}
