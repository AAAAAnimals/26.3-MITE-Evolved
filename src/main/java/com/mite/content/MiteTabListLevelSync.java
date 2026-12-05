package com.mite.content;

import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Server-side tab-list level synchronization helpers. */
public final class MiteTabListLevelSync {
	private MiteTabListLevelSync() {
	}

	public static void syncDisplayName(Player player) {
		if (!(player instanceof ServerPlayer serverPlayer)) return;
		var server = serverPlayer.level().getServer();
		if (server == null) return;
		server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
				ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME, serverPlayer));
	}
}
