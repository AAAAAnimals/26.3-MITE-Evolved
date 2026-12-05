package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.R196ServerListClock;
import net.minecraft.server.ServerInfo;
import net.minecraft.server.network.LegacyQueryHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** jy:202-230: both old server-list ping response formats use the same timed MOTD. */
@Mixin(LegacyQueryHandler.class)
public abstract class R196LegacyQueryMotdMixin {
	@WrapOperation(method = {"createVersion0Response", "createVersion1Response"},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/ServerInfo;getMotd()Ljava/lang/String;"), require = 2)
	private static String mite$appendOverworldHour(ServerInfo server, Operation<String> original) {
		String motd = original.call(server);
		if (server instanceof R196ServerListClock clock) {
			String suffix = clock.mite$serverListClockSuffix();
			if (!suffix.isEmpty()) {
				return motd + suffix;
			}
		}
		return motd;
	}
}
