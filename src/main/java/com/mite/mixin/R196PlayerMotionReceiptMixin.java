package com.mite.mixin;

import com.mite.content.MiteR196ReceivedPlayerMotion;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 ka:102-111 receipt before position validation/commit, for ordinary modern MovePlayer packets.
 * AFTER the thread gate prevents a network-thread write before scheduled server-thread processing.
 * Modern omitted stationary packets, old riding sentinel and block-placement correction remain outside this repair.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class R196PlayerMotionReceiptMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handleMovePlayer(Lnet/minecraft/network/protocol/game/ServerboundMovePlayerPacket;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V", shift = At.Shift.AFTER),
            require = 1, allow = 1)
    private void mite$r196ReceivePlayerMotion(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        MiteR196ReceivedPlayerMotion state = (MiteR196ReceivedPlayerMotion) this.player;
        if (packet.hasPosition()) {
            state.mite$r196ReceiveMotion(packet.getX(0.0) - this.player.getX(),
                    packet.getZ(0.0) - this.player.getZ());
        } else {
            state.mite$r196ReceiveMotion(0.0, 0.0);
        }
    }
}
