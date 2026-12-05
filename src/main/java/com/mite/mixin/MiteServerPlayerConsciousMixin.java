package com.mite.mixin;

import com.mite.content.MiteConsciousState;
import com.mite.content.MiteConsciousStateHolder;

import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 服务端 {@code conscious_state}（{@code uf:27}）+ {@code jv.isSleeping:1606-1608}
 * （{@code conscious_state == sleeping}）——工单 #41。
 *
 * <p><b>登记（适配/风险）</b>：现代 {@code ServerPlayer.isSleeping()} 以 {@code sleepingPos} 判定，
 * 被大量原版逻辑（睡眠投票/时间跳过/床占用）使用。端口改为 R196 语义后，玩家上床到「客户端渐睡 100 tick
 * 回报 {@code sleeping}」期间 {@code isSleeping()} 为 false → 原版睡眠计数延后 ~5s（与 R196 一致），
 * 但**未游戏验证**；若异常可回退为「仅客户端 isSleeping」。
 */
@Mixin(net.minecraft.world.entity.LivingEntity.class)
public abstract class MiteServerPlayerConsciousMixin implements MiteConsciousStateHolder {
	@Unique
	private MiteConsciousState mite$consciousState = MiteConsciousState.FULLY_AWAKE;

	@Override
	public MiteConsciousState mite$getConsciousState() {
		return this.mite$consciousState;
	}

	@Override
	public void mite$setConsciousState(MiteConsciousState state) {
		this.mite$consciousState = state;
	}

	/** R196 {@code jv.isSleeping:1606-1608}（26.3 中 {@code isSleeping} 声明于 {@code LivingEntity}，故挂 {@code Player} 并限服务端）。 */
	@Inject(method = "isSleeping", at = @At("HEAD"), cancellable = true)
	private void mite$r196IsSleeping(CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof ServerPlayer)) {
			return; // 客户端语义由 MiteConsciousTickMixin 承担
		}

		cir.setReturnValue(this.mite$consciousState == MiteConsciousState.SLEEPING);
	}
}
