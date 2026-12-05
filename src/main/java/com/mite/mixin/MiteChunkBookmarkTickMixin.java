package com.mite.mixin;

import com.mite.content.MiteChunkTimeForwarding;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #48 接线步骤 ③：区块被 tick 时推进时间书签（canonical {@code js:1025-1029}）。
 *
 * <p>{@code js} 的区块 tick 循环中：{@code chunk.last_total_world_time == 0 ? 当前总世界时间 : ++}。
 * 端口挂在现代 {@code ServerLevel.tickChunk}（对每个「被 tick 的区块」调用一次）的 TAIL。
 *
 * <p><b>登记（适配）</b>：① 持久化用 Fabric 持久附加 → 每 tick 写会把区块标记 unsaved（自动保存反复写盘），
 * 与 R196「字段直接自增、不置 {@code modified}」不同——**纯 I/O 差异**（游戏行为一致）；R196 亦会周期性重存
 * （{@code adr.needsSaving:1503-1508}）。② R196 的「总世界时间」{@code js.I()} 以现代 {@code ServerLevel.getGameTime()}
 * 表达（跨维度共享，R196 亦为世界级计数）。
 *
 * <p><b>2026-10-27 F-0577 接线变更（W10）</b>：本 mixin 的 {@code tickChunk TAIL} 在当前实现里<b>不可达</b> —— R196WeatherMixin
 * 已把 {@code ServerLevel.tickChunk} 在 HEAD 处 cancel 并整段替换为 canonical {@code js:942-1033} 链（含 tickTiles、无流体随机刻）。
 * canonical {@code js:1025-1029} 的书签推进挂在同一条链的末尾，现由 R196WeatherMixin 链末直接调用
 * {@code MiteChunkTimeForwarding.onChunkTicked}（同一位置、每 tick 一次），故「每区块 tick 推进一次」的语义不变；
 * <p><b>冗余兜底（2026-10-27 W10）</b>：本注入在当前配置下**不可达**（同方法 HEAD 处已被 {@code R196WeatherMixin} cancel）；保留它是可达性信号 —— 若将来链末的 {@code onChunkTicked} 调用缺失或被误删，本注入随之失效、系统即退化为现代 {@code tickChunk} 语义，便于定位，不要删。
 * 本 TAIL 注入仅作冗余兜底保留（HEAD cancel 存在时永不触发）。若将来取消 HEAD cancel，必须删除两者之一，否则会重复自增。
 */
@Mixin(ServerLevel.class)
public abstract class MiteChunkBookmarkTickMixin {
	@Inject(method = "tickChunk", at = @At("TAIL"))
	private void mite$timeForwardingBookmark(LevelChunk chunk, int tickSpeed, CallbackInfo ci) {
		ServerLevel self = (ServerLevel) (Object) this;
		MiteChunkTimeForwarding.onChunkTicked(chunk, self.getGameTime());
	}
}