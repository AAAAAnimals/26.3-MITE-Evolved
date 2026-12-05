package com.mite.mixin.client;

import com.mite.client.MiteConsciousStateClient;

import net.minecraft.client.player.LocalPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 客户端睡眠四态（{@code bdi.isSleeping:339-341} = {@code conscious_state == sleeping}；
 * {@code bdi.l_():64-78} 状态机）——工单 #41。
 */
@Mixin(LocalPlayer.class)
public abstract class MiteConsciousTickMixin {
	/** R196 {@code bdi.l_():64-78}。 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$consciousTick(CallbackInfo ci) {
		MiteConsciousStateClient.tick((LocalPlayer) (Object) this);
	}
}
