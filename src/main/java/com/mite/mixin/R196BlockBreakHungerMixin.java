package com.mite.mixin;

import com.mite.food.MiteActivityHunger;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 主线 03「挖方块耗饥饿」：canonical 有两处式子，都在客户端 {@code bdc.java}（= PlayerControllerMP），
 * 且都**乘耐力**（{@code aaw.java:401-402 getEnduranceModifier = 1.0F - 耐力等级*0.2}）。
 *
 * <ul>
 *   <li><b>持续挖掘，每 tick 一次</b> —— {@code bdc.java:200-202}：
 *       {@code this.g = this.g + this.a.h.getDamageVsBlock(...);} 然后
 *       {@code this.a.h.addHungerClientSide(0.01F * aaw.getEnduranceModifier(this.a.h));}。
 *       该句位于完成判定 {@code if (this.g >= 1.0F)}（{@code :209-216}，转 {@code onPlayerDestroyBlock}）**之前**，
 *       所以挖穿的这一 tick 也算一次，而完成瞬间**不额外加**。</li>
 *   <li><b>瞬时挖穿（一次点击即破坏）</b> —— {@code bdc.java:159-161}：
 *       {@code if (var5 > 0 && damage_vs_block >= 1.0F)} 里先 {@code this.onPlayerDestroyBlock(par1, par2, par3, face);}
 *       再 {@code this.a.h.addHungerClientSide(0.01F * aaw.getEnduranceModifier(this.a.h));}（破坏之后结算）。</li>
 *   <li>创造模式走 {@code bdc.java:140-141}（只 clickBlockCreative + {@code this.i = 5}），**不收饥饿**；
 *       {@code uf.java:1836-1845} 的 addHunger* 也只门 {@code !bG.d}（无敌）与 {@code !bG.a}（instabuild），
 *       与 {@link MiteActivityHunger#add} 的旁观/无敌/instabuild 门一致。</li>
 * </ul>
 *
 * <p>端口在服务端正常挖掘进度更新后、播放命中事件前扣一次，跳过独立的延迟完成分支。
 * 瞬时挖穿挂在 {@code handleBlockBreakAction} 的 {@code "insta mine"} 分支，完成后扣一次。
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class R196BlockBreakHungerMixin {
	@Shadow
	@Final
	protected ServerPlayer player;

	/** {@code bdc.java:200-202}: charge after the active progress update, before its hit event. */
	@Inject(method = "tick", at = @At(value = "INVOKE", shift = At.Shift.AFTER, ordinal = 1,
			target = "Lnet/minecraft/server/level/ServerPlayerGameMode;incrementDestroyProgress(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;I)F"))
	private void mite$continuousDigHunger(CallbackInfo ci) {
		MiteActivityHunger.add(this.player, 0.01F);
	}

	/** {@code bdc.java:159-161}：一次点击即破坏时 {@code 0.01F * enduranceModifier}（破坏之后结算）。 */
	@Redirect(method = "handleBlockBreakAction", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayerGameMode;destroyAndAck(Lnet/minecraft/core/BlockPos;ILjava/lang/String;)V"))
	private void mite$instantDigHunger(ServerPlayerGameMode gameMode, BlockPos pos, int sequence, String exitId) {
		gameMode.destroyAndAck(pos, sequence, exitId);
		// 只有 "insta mine"（blockState 非空气且 getDestroyProgress >= 1.0F）对应 canonical 的瞬时破坏式子。
		if ("insta mine".equals(exitId)) MiteActivityHunger.add(this.player, 0.01F);
	}
}
