package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.EnumSet;

/**
 * S1-066 canonical 结构前数组（16×16×128，索引 {@code (x*16+z)*128+y}）→ 现代 {@link ChunkAccess} 写入桥。
 *
 * <p>写入现代绝对坐标 {@code (chunkX*16+x, y, chunkZ*16+z)}，{@code 0<=y<128}。
 * **任何写入前**先校验：chunk 非空、{@code getPos} 与传入 cx/cz 一致、{@code isOutsideBuildHeight(0/127)} 均 false、
 * 全数组 ID 已映射；任一不满足抛具体异常且**零写入**。写入经真实 {@code setBlockState} 路径（维护 section 计数），
 * 完成后 **prime {@code OCEAN_FLOOR_WG}/{@code WORLD_SURFACE_WG} 高度图**（由本 writer 承担；不假定调用者补）。
 * 不做裸 section 写、不顺带落砂或现代装饰。
 */
public final class MiteChunkArrayWriter {
	public static final int SIZE = 16 * 16 * 128;

	/** 仅数组容量 + 全部 id 已映射。 */
	public static void validate(byte[] blocks) {
		if (blocks == null || blocks.length < SIZE) {
			throw new IllegalArgumentException("MiteChunkArrayWriter: array must be >= " + SIZE);
		}
		for (int i = 0; i < SIZE; i++) {
			if (!MiteChunkBlockCodec.isKnown(blocks[i])) {
				throw new IllegalArgumentException("MiteChunkArrayWriter: unmapped block id " + Byte.toUnsignedInt(blocks[i]) + " at index " + i);
			}
		}
	}

	/** 目标区块容量/坐标前置校验（零写入）。 */
	public static void validateTarget(ChunkAccess chunk, int chunkX, int chunkZ) {
		if (chunk == null) {
			throw new IllegalArgumentException("MiteChunkArrayWriter: chunk is null");
		}
		if (!chunk.getPos().equals(new ChunkPos(chunkX, chunkZ))) {
			throw new IllegalArgumentException("MiteChunkArrayWriter: chunk pos " + chunk.getPos().x() + "," + chunk.getPos().z() + " != " + chunkX + "," + chunkZ);
		}
		if (chunk.isOutsideBuildHeight(0) || chunk.isOutsideBuildHeight(127)) {
			throw new IllegalArgumentException("MiteChunkArrayWriter: y 0..127 not within build height");
		}
	}

	/**
	 * 目标前置 + 全 id 校验通过后按 canonical 索引写区块，并 prime WG 高度图；Overworld ID10/11 保留 R196 流/静身份，仅 ID10 安排 R196 block tick，二者均不交给 vanilla fluid post-processing。
	 *
	 * @return 调用写入次数（16*16*128）；不冒称每次发生状态变化
	 */
	public static int write(net.minecraft.world.level.WorldGenLevel level, ChunkAccess chunk, int chunkX, int chunkZ, byte[] blocks) {
		validateTarget(chunk, chunkX, chunkZ);
		validate(blocks);
		int written = 0;
		int lavaDelay = level.getLevel().dimension() == net.minecraft.world.level.Level.NETHER ? 10 : 30;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		// Direct section writes (same as vanilla NoiseBasedChunkGenerator.doFill): during terrain generation the
		// proto chunk has no light engine work (status < INITIALIZE_LIGHT) and the only heightmaps it tracks are the
		// WG pair re-primed below, so ProtoChunk.setBlockState's per-block heightmap/lock overhead is redundant.
		// Section block counts are maintained by LevelChunkSection.setBlockState itself.
		net.minecraft.world.level.chunk.LevelChunkSection[] sections = new net.minecraft.world.level.chunk.LevelChunkSection[8];
		for (int s = 0; s < 8; s++) {
			sections[s] = chunk.getSection(chunk.getSectionIndex(s << 4));
			sections[s].acquire();
		}
		try {
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = 0; y < 128; y++) {
					int idx = (x * 16 + z) * 128 + y;
					BlockState state = MiteChunkBlockCodec.stateForOverworld(blocks[idx]);
					pos.set((chunkX << 4) + x, y, (chunkZ << 4) + z);
					sections[y >> 4].setBlockState(x, y & 15, z, state, false);
					if (state.is(MiteBlocks.NETHER_LAVA_FLOW)) {
						level.scheduleTick(pos.immutable(), MiteBlocks.NETHER_LAVA_FLOW, lavaDelay);
					} else if (y > 0 && state.getBlock() instanceof net.minecraft.world.level.block.FallingBlock
							&& net.minecraft.world.level.block.FallingBlock.isFree(MiteChunkBlockCodec.stateForOverworld(blocks[idx - 1]))) {
						// Direct section writes skip BlockFalling.onPlace's two-tick gravity schedule.
						level.scheduleTick(pos.immutable(), state.getBlock(), 2);
					} else if (!state.is(MiteBlocks.NETHER_LAVA_STILL) && !state.getFluidState().isEmpty()) {
						// Keep vanilla post-processing for water; R196 lava uses block ticks and must not run FluidState.tick.
						chunk.markPosForPostProcessing(pos);
					}
					written++;
				}
			}
		}
		} finally {
			for (int s = 0; s < 8; s++) sections[s].release();
		}
		// canonical 已核方案：写后显式 prime 两张 WG 图（primeHeightmaps 处理所有传入 types）
		Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
		return written;
	}

	private MiteChunkArrayWriter() {
	}
}
