package com.mite.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/** aep.d -> 地形/表层/aes洞穴 -> adr地幔metadata；由 preset 进入真实 fortress/population 生产链。 */
public final class MiteNetherChunkGenerator extends ChunkGenerator {
	public static final MapCodec<MiteNetherChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
			Codec.LONG.fieldOf("seed").forGetter(g -> g.seed)).apply(inst, MiteNetherChunkGenerator::new));
	private final long seed;
	// aep.i belongs to the provider, not a decorated chunk or its newest neighbor.
	// The two live callbacks synchronize on this generator so a population callback
	// consumes the current terrain stream continuously; preview queries below use
	// independent temporary terrain and must not reset that live stream.
	private MiteNetherTerrain providerTerrain;
	private Object providerWorld;
	private long providerSeed;
	public MiteNetherChunkGenerator(BiomeSource biomes, long seed) { super(biomes); this.seed = seed; }
	@Override protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }

	private byte[] terrain(long worldSeed, int cx, int cz) {
		byte[] blocks = new byte[32768];
		new MiteNetherTerrain(worldSeed, MiteChunkBlockCodec.MANTLE).generate(cx, cz, blocks);
		new MiteNetherCaves().generate(worldSeed, cx, cz, blocks);
		return blocks;
	}

	/** Called only while holding this generator's monitor, from live generation callbacks. */
	private MiteNetherTerrain providerTerrain(Object world, long worldSeed) {
		if (providerTerrain == null) {
			providerWorld = world;
			providerSeed = worldSeed;
			providerTerrain = new MiteNetherTerrain(worldSeed, MiteChunkBlockCodec.MANTLE);
		} else if (providerWorld != world || providerSeed != worldSeed) {
			throw new IllegalStateException("R196 Nether provider cannot be shared across live worlds or seeds");
		}
		return providerTerrain;
	}
	private static BlockState state(byte value, int y) {
		// canonical（O-026 项 2 引证）：87=aqz.bg hellrock/netherrack（aqz.java:127）、88=aqz.bh hellsand/soul_sand
		// （aqz.java:128）、13=aqz.K gravel 的 nether_gravel **子型**（子型名 aoo.java:4；写 meta=2 见 adr.java:132-133）、
		// 95=aqz.mantleOrCore 的 core/mantle 子型（adr.java:136-138：y<1 ⇒ core，否则 mantle）。
		return switch (Byte.toUnsignedInt(value)) {
			case 87 -> Blocks.NETHERRACK.defaultBlockState();
			case 88 -> Blocks.SOUL_SAND.defaultBlockState();
			// aep terrain ids 10/11 must keep the R196 block-tick owner, not host lava.
			case MiteChunkBlockCodec.LAVA_FLOW -> MiteBlocks.NETHER_LAVA_FLOW.defaultBlockState();
			case MiteChunkBlockCodec.LAVA_STILL -> MiteBlocks.NETHER_LAVA_STILL.defaultBlockState();
			// aoo: nether surface gravel is the nether_gravel subtype.
			case 13 -> MiteBlocks.NETHER_GRAVEL.defaultBlockState();
			case MiteChunkBlockCodec.MANTLE -> (y < 1 ? MiteBlocks.CORE : MiteBlocks.MANTLE).defaultBlockState();
			default -> MiteChunkBlockCodec.state(value);
		};
	}
	@Override public synchronized CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
			StructureManager structures, BiomeManager biomes, WorldGenRegion region, Set<Holder<Biome>> possibleBiomes) {
		int cx = chunk.getPos().x(), cz = chunk.getPos().z();
		byte[] blocks = new byte[32768];
		providerTerrain(region.getLevel(), randomState.seed()).generate(cx, cz, blocks);
		new MiteNetherCaves().generate(randomState.seed(), cx, cz, blocks);
		// aep.d:189-191: caves have run; prepare starts before publishing terrain.
		MiteNetherFortressBinding.prepare(region.getLevel(), cx, cz);
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < 128; y++) {
			chunk.setBlockState(new BlockPos(cx * 16 + x, y, cz * 16 + z), state(blocks[(x * 16 + z) * 128 + y], y), 0);
		}
		Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
		return CompletableFuture.completedFuture(chunk);
	}
	@Override public int getGenDepth() { return 128; }
	@Override public int getMinY() { return 0; }
	@Override public int getSeaLevel() { return 32; }
	@Override public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heights, RandomState randomState) {
		byte[] blocks = terrain(randomState.seed(), x >> 4, z >> 4);
		int base = ((x & 15) * 16 + (z & 15)) * 128;
		for (int y = 127; y >= 0; y--) if (type.isOpaque().test(state(blocks[base + y], y))) return y + 1;
		return 0;
	}
	@Override public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heights, RandomState randomState) {
		byte[] blocks = terrain(randomState.seed(), x >> 4, z >> 4);
		int base = ((x & 15) * 16 + (z & 15)) * 128;
		BlockState[] column = new BlockState[128];
		for (int y = 0; y < 128; y++) column[y] = state(blocks[base + y], y);
		return new NoiseColumn(0, column);
	}
	@Override public void spawnOriginalMobs(WorldGenRegion region) { }
	@Override public synchronized void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		int cx = chunk.getPos().x(), cz = chunk.getPos().z();
		MiteNetherWorldAdapter world = new MiteNetherWorldAdapter(level);
		// aep.a:322-413 never reseeds i: consecutive populations continue the same
		// stream, including the state after noise construction if no terrain was made.
		// The modern FEATURES callback is still not jr.c -> adr.a's synchronous
		// loaded-current/left/up/left-up dispatch; that scheduling gap is explicit.
		java.util.Random population = providerTerrain(level.getLevel(), level.getSeed()).currentRandom();
		// E-05：R196 地狱 population（aep.a:322-413）跨区块读写，熔岩即时 tick（js:1052-1059）可递归很深；
		// 26.3 对每次越区读写都 ERROR 日志 + log4j 栈回溯，深递归时回溯在 JVM 内越界 ⇒ EXCEPTION_ACCESS_VIOLATION
		// （hs_err_pid26168，2026-11-12 11:08）。只在此作用域内静默该日志，读写行为不变。
		MiteR196PopulationReads.begin();
		try {
			MiteNetherDecoration.decorate(world, population, cx, cz, 196);
		} finally {
			MiteR196PopulationReads.end();
		}
	}
	@Override public void addDebugScreenInfo(List<String> lines, RandomState randomState, BlockPos pos, SamplerContext context) { }
}
