package com.mite.mixin;

import com.mite.content.MiteLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Add the R196 experience level to the multiplayer player list. The server's
 * display-name packet is the only tab-list field that carries per-player text.
 */
@Mixin(ServerPlayer.class)
public abstract class MiteTabListLevelMixin {
	@Inject(method = "getTabListDisplayName", at = @At("HEAD"), cancellable = true)
	private void mite$appendR196Level(CallbackInfoReturnable<Component> cir) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		var name = player.getDisplayName().copy();
		int level = MiteLevel.experienceLevel(player);
		cir.setReturnValue(name.append(Component.literal(" [Lv. " + level + "]")));
	}
}
