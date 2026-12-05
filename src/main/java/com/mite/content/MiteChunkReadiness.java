package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * O-056 修法 A —— canonical「跨区块读写可见性」判据的唯一实现点（**只对齐可见性语义，不改任何 RNG/公式**）。
 *
 * <p>canonical 依据：
 * <ul>
 *   <li>{@code abw.c(cx,cz)} / {@code abw.f(x,y,z):965-967}：读/写前要求「区块存在于提供者 map 中」；</li>
 *   <li>未加载时的规范行为：读 {@code abw.a(x,y,z)} 返回 {@code 0}（空气）；写 {@code abw.f(x,y,z,id,meta,2)}
 *       **静默丢弃**；高度 {@code abw.f(x,z):1418-1429} 返回 {@code 0}（端口 {@code MiteLakeWorldAdapter.getHeight} 同契约）；
 *       {@code abw.isAirOrPassableBlock(x,y,z,l):5537-5555} 在 {@code !f(x,y,z)} 时判 {@code false}；</li>
 *   <li>写入窗口：{@code acu.a:87-89} 每次装饰调用写 {@code origin+8+nextInt(16)}（自身 local 8..15 + 邻块 local 0..7）
 *       ⇒ 跨区块读写是规范行为，**不是**端口可省略的部分。</li>
 * </ul>
 *
 * <p>端口等价判据 = 「区块在可写半径内 **且其地形已写入**」。端口的地形数组正是在
 * {@code MiteOverworldChunkGenerator.buildTerrain}（26.3 的 {@code ChunkStatus.TERRAIN} 步；该步名见
 * 实例存档里端口区块的 {@code Status=minecraft:terrain}）写入，故判据取
 * {@code getPersistedStatus().isOrAfter(ChunkStatus.TERRAIN)}：半径内但尚未到达该步的区块，
 * 按 canonical「未加载」处理（读 0 / 写丢弃），**不依赖**「后续地形会覆盖」这一现代实现细节。
 */
public final class MiteChunkReadiness {
	private MiteChunkReadiness() {
	}

	/** true = 该 (x,z) 所在区块的地形已写入，可读可写（canonical「区块已在提供者 map 中」）。 */
	public static boolean ready(LevelReader level, int x, int z) {
		if (level instanceof MiteUnderworldPopulationRegion region) {
			return region.hasCanonicalTerrainChunk(x >> 4, z >> 4);
		}
		BlockPos pos = new BlockPos(x, 0, z);
		if (!level.hasChunkAt(pos)) {
			return false;
		}
		net.minecraft.world.level.chunk.ChunkAccess chunk = level.getChunk(x >> 4, z >> 4);
		if (chunk == null) {
			// 生产路径（WorldGenRegion.getChunk require=true）永不返回 null；离线守卫以 null 桩表示
			// 「已加载、状态未知」，按已就绪处理（守卫验证的是*行为*，不是状态机）。
			return true;
		}
		return chunk.getPersistedStatus().isOrAfter(ChunkStatus.TERRAIN);
	}
}
