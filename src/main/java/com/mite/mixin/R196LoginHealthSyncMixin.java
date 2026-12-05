package com.mite.mixin;

import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Send the level-dependent limits before the initial health and entity tracking data. */
@Mixin(PlayerList.class)
public abstract class R196LoginHealthSyncMixin {
	@Inject(method = "placeNewPlayer", at = @At(value = "INVOKE", target =
			"Lnet/minecraft/server/level/ServerLevel;addNewPlayer(Lnet/minecraft/server/level/ServerPlayer;)V"))
	private void mite$sendExperienceBeforeHealth(Connection connection, ServerPlayer player,
			CommonListenerCookie cookie, CallbackInfo ci) {
		player.connection.send(new ClientboundSetExperiencePacket(player.experienceProgress,
				player.totalExperience, player.experienceLevel));
		var food = player.getFoodData();
		player.connection.send(new ClientboundSetHealthPacket(player.getHealth(), food.getFoodLevel(), food.getSaturationLevel()));
	}
}
