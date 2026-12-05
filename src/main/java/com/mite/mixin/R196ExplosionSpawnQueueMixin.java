package com.mite.mixin;

import com.mite.content.MiteExplosionDropContext;
import com.mite.content.MiteSpawnPendingList;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 爆炸掉落「延迟 1 tick 入世」队列（FS-DROP-02）：
 *
 * <pre>
 * aqz.dropBlockAsItem_do:1380-1384：wasExploded ⇒ world.addToSpawnPendingList(entity, world.I() + 1L)
 * abw.checkPendingEntitySpawns:3298-3310：每 tick 把 scheduled_spawn_time &lt;= I() 的实体入世（插入序）
 * </pre>
 *
 * <p>现代爆炸在 {@code ServerExplosion.interactWithBlocks:214-225} 的方块阶段末尾统一
 * {@code Block.popResource(...)}；本 mixin 在该方法全程置「待生成窗口」标志，并把该窗口内的
 * {@code Level.addFreshEntity} 重定向为 {@link MiteSpawnPendingList#enqueue}（scheduled = 当前 world clock + 1）。
 * 窗口外的普通掉落仍立即入世（{@code aqz:1383 world.d}）。冲刷见 {@link R196PendingSpawnFlushMixin}。
 */
@Mixin(ServerExplosion.class)
public abstract class R196ExplosionSpawnQueueMixin {
	@Inject(method = "interactWithBlocks", at = @At("HEAD"))
	private void mite$enterPendingWindow(java.util.List<net.minecraft.core.BlockPos> targetBlocks, CallbackInfo ci) {
		MiteExplosionDropContext.enterPendingSpawnWindow();
	}

	@Inject(method = "interactWithBlocks", at = @At("RETURN"))
	private void mite$exitPendingWindow(java.util.List<net.minecraft.core.BlockPos> targetBlocks, CallbackInfo ci) {
		MiteExplosionDropContext.exitPendingSpawnWindow();
	}
}
