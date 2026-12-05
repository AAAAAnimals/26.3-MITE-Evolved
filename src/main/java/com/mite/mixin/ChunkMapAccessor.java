package com.mite.mixin;

import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 工单 #48：暴露 {@link ChunkMap#visibleChunkMap}，用于「遍历全部已加载区块」。
 *
 * <p>canonical {@code js.tickBlocksInFastForward():905/916} 遍历区块提供器的已加载区块集合 {@code this.G}。
 * 现代无对应 public 集合（{@code ChunkMap.size()} 仅计数）→ 以 {@code visibleChunkMap} 的
 * {@link ChunkHolder} 值集近似（取 {@code getTickingChunk() != null} 者）。
 */
@Mixin(ChunkMap.class)
public interface ChunkMapAccessor {
	@Accessor("visibleChunkMap")
	Long2ObjectLinkedOpenHashMap<ChunkHolder> mite$visibleChunkMap();

	@Accessor("level")
	ServerLevel mite$level();

	/** Chunk-source main-thread executor: drained by ServerChunkCache.managedBlock, unlike the server queue. */
	@Accessor("mainThreadExecutor")
	net.minecraft.util.thread.BlockableEventLoop<Runnable> mite$mainThreadExecutor();
}
