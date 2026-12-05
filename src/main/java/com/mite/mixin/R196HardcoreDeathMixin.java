package com.mite.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.UserBanListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 ka:539-559: a dead hardcore guest leaves permanently, not as a spectator. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class R196HardcoreDeathMixin {
	@Shadow public ServerPlayer player;

	@Inject(method = "handleClientCommand", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"),
			cancellable = true)
	private void mite$finishHardcoreDeath(ServerboundClientCommandPacket packet, CallbackInfo ci) {
		var server = this.player.level().getServer();
		if (packet.getAction() != ServerboundClientCommandPacket.Action.PERFORM_RESPAWN
				|| !server.isHardcore() || this.player.wonGame || this.player.getHealth() > 0.0F) return;
		ci.cancel();
		var identity = this.player.nameAndId();
		if (server.isSingleplayerOwner(identity)) return; // The integrated owner's delete button owns shutdown and deletion.
		server.getPlayerList().getBans().add(new UserBanListEntry(identity, null, null, null, "Death in Hardcore"));
		this.player.connection.disconnect(Component.literal("You have died. Game over, man, it's game over!"));
	}
}
