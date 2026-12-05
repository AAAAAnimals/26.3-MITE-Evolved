package com.mite.mixin.client;

import com.mite.client.MiteConsciousStateClient;
import com.mite.content.MiteConsciousState;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 客户端睡眠四态（{@code bdi.isSleeping:339-341} + {@code bdi.getOutOfBed:343-347}）——工单 #41。
 *
 * <p><b>26.3 适配</b>：{@code isSleeping}/{@code stopSleeping} 均声明于 {@code LivingEntity}
 * （{@code LocalPlayer} 仅继承）→ 本 mixin 挂 {@code LivingEntity}，并以 {@code instanceof LocalPlayer}
 * 限定本地玩家（本文件属客户端 mixins，仅客户端加载）。状态机 tick 仍在
 * {@link MiteConsciousTickMixin}（挂 {@code LocalPlayer.tick}）。
 */
@Mixin(LivingEntity.class)
public abstract class MiteConsciousLivingMixin {
	/** R196 {@code bdi.isSleeping:339-341}。 */
	@Inject(method = "isSleeping", at = @At("HEAD"), cancellable = true)
	private void mite$r196IsSleeping(CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof LocalPlayer)) {
			return;
		}

		cir.setReturnValue(MiteConsciousStateClient.state() == MiteConsciousState.SLEEPING);
	}

	/** R196 {@code bdi.getOutOfBed:343-347}（离床清 {@code falling_asleep_counter}）。 */
	@Inject(method = "stopSleeping", at = @At("HEAD"))
	private void mite$r196GetOutOfBed(CallbackInfo ci) {
		if (!((Object) this instanceof LocalPlayer)) {
			return;
		}

		MiteConsciousStateClient.onGetOutOfBed();
	}
}
