package com.mite.mixin;

import java.util.function.BooleanSupplier;

import com.mite.content.MiteTimeForwardingRuntime;

import net.minecraft.server.level.ServerLevel;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #48 接线步骤 ②④⑤：在 {@code ServerLevel.tick} 内驱动区块时间快进（canonical {@code js.b():209}）。
 *
 * <p>注入 {@code getChunkSource().tick(...)} 之前，以对齐 R196 相对次序：
 * 区块提供器 tick（{@code js:208}）→ 快进（{@code js:209}）→ … → 常规方块随机刻（{@code js:228}）。
 * 此时 {@code advanceWeatherCycle} 与 {@code tickTime}（gameTime+1）已在该 tick 内执行，
 * 故回补看到的是本 tick 的当前时间；随后常规 {@code tickChunk} 的书签推进（{@code MiteChunkBookmarkTickMixin}）
 * 与之保持同步（见 {@code RESOURCE-USE.md} #48 条目）。
 */
@Mixin(ServerLevel.class)
public abstract class MiteTimeForwardingTickMixin {
	@Inject(
			method = "tick",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/server/level/ServerChunkCache;tick(Ljava/util/function/BooleanSupplier;Z)V",
					shift = At.Shift.BEFORE
			)
	)
	private void mite$tickBlocksInFastForward(BooleanSupplier haveTime, CallbackInfo ci) {
		MiteTimeForwardingRuntime.tickBlocksInFastForward((ServerLevel) (Object) this);
	}
}
