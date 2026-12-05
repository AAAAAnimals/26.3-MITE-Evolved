package com.mite.mixin;

import java.util.function.Consumer;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 随机刻/区块刻的覆盖范围（{@code FS-TIME-07}）。
 *
 * <p>canonical：{@code abw.setActivePlayerChunks():3414-3432} 每个玩家取
 * {@code ls.c(posX / 16.0)} ± {@code byte var5 = 7}（15×15 区块）加入活动集合 {@code this.G}
 * （多个玩家取并集，允许重复加入）；{@code js.g():947-1023} 只遍历 {@code this.G} 做区块刻
 * （降水/雷/随机刻）。
 *
 * <p>端口：{@code ServerChunkCache.tickChunks:395} 的
 * {@code chunkMap.forEachBlockTickingChunk(chunk -> level.tickChunk(chunk, tickSpeed))} 遍历的是
 * 「entity-ticking range」（随 simulation-distance，默认 10 ⇒ 21×21），比 R196 大。
 *
 * <p><b>只过滤随机刻这条路径</b>：在 {@code forEachBlockTickingChunk} 的消费端加「是否落在任一玩家
 * 半径 7 区块内」判定；<b>不动 simulation-distance</b>（那会连带改实体刻/生成/卸载）。
 * R196 的 {@code this.G} 是每 tick 重建的玩家并集，故这里也按当前玩家位置即时判定。
 *
 * <p><b>登记</b>：现代只遍历已「block ticking」的区块（entity-ticking range 内且已加载），
 * 半径 7 的并集在 simulation-distance 10 下是本集合的子集，故结果与「R196 活动集合 ∩ 已加载」一致。
 */
@Mixin(ServerChunkCache.class)
public abstract class R196RandomTickRangeMixin {
	/** canonical {@code abw:3422} {@code byte var5 = 7;} */
	@Unique
	private static final int MITE_R196_ACTIVE_PLAYER_CHUNK_RADIUS = 7;

	@Shadow
	@Final
	private ServerLevel level;

	@Redirect(
			method = "tickChunks(Lnet/minecraft/util/profiling/ProfilerFiller;)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/server/level/ChunkMap;forEachBlockTickingChunk(Ljava/util/function/Consumer;)V"
			)
	)
	private void mite$randomTickWithinPlayerChunks(final ChunkMap chunkMap, final Consumer<LevelChunk> consumer) {
		chunkMap.forEachBlockTickingChunk(chunk -> {
			if (this.mite$isWithinActivePlayerChunks(chunk.getPos())) {
				consumer.accept(chunk);
			}
		});
	}

	/** {@code this.G.contains(chunkPos)} 的等价判定：任一玩家 15×15 并集。 */
	@Unique
	private boolean mite$isWithinActivePlayerChunks(final ChunkPos pos) {
		for (Player player : this.level.players()) {
			ChunkPos playerChunk = player.chunkPosition();
			if (Math.abs(pos.x() - playerChunk.x()) <= MITE_R196_ACTIVE_PLAYER_CHUNK_RADIUS
					&& Math.abs(pos.z() - playerChunk.z()) <= MITE_R196_ACTIVE_PLAYER_CHUNK_RADIUS) {
				return true;
			}
		}

		return false;
	}
}
