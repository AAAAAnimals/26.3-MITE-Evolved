package com.mite.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A-418 (logout half): R196 keeps the pearl as an ordinary world entity when the owner disconnects
 * (ka.java:374-386, us.java:27-41). Modern PlayerList.remove:319-321 marks each pearl
 * UNLOADED_WITH_PLAYER. Returning an empty set skips that freeze.
 * 未游戏验证。
 */
@Mixin(PlayerList.class)
public abstract class R196EnderPearlLogoutMixin {
	@Redirect(method = "remove", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;getEnderPearls()Ljava/util/Set;"))
	private java.util.Set<?> mite$r196LeavePearlsFlying(ServerPlayer player) {
		return java.util.Set.of();
	}
}
