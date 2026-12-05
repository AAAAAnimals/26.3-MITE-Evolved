package com.mite.mixin;

import com.mite.content.MiteLastReceivedMotion;

import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * AI-M15：canonical {@code ka.java:102-111} 在 handleFlying 应用位置之前写 {@code last_received_motion_x/z}。
 * ev(Pos)/ew(PosLook) ↔ 现代 {@code hasPosition()}；其余（Rot/StatusOnly）→ 0。
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class R196LastReceivedMotionMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
			shift = At.Shift.AFTER))
	private void mite$recordLastReceivedMotion(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
		if (packet.hasPosition()) {
			// ka.java:109-110
			MiteLastReceivedMotion.set(this.player, packet.getX(0.0) - this.player.getX(), packet.getZ(0.0) - this.player.getZ());
		} else {
			// ka.java:106-107
			MiteLastReceivedMotion.set(this.player, 0.0, 0.0);
		}
	}
}
