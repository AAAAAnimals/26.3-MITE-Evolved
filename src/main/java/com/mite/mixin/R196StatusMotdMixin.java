package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.R196ServerListClock;
import net.minecraft.network.protocol.status.ServerStatus;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerHandshakePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerHandshakePacketListenerImpl.class)
public abstract class R196StatusMotdMixin {
	@WrapOperation(method = "handleIntention", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/MinecraftServer;getStatus()Lnet/minecraft/network/protocol/status/ServerStatus;"))
	private ServerStatus mite$appendOverworldHour(MinecraftServer server, Operation<ServerStatus> original) {
		ServerStatus status = original.call(server);
		if (status == null) {
			return null;
		}
		String suffix = ((R196ServerListClock) server).mite$serverListClockSuffix();
		if (suffix.isEmpty()) {
			return status;
		}
		// Make a per-ping copy; keep the vanilla status cache and the configured MOTD untouched.
		return new ServerStatus(status.description().copy().append(suffix), status.players(), status.version(),
				status.favicon(), status.enforcesSecureChat());
	}
}
