package com.mite.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.util.Util;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * S1-066 主线01：地下世界（维度 -2）现代 {@link ChunkGenerator}（canonical {@code ChunkProviderUnderworld}）。
 *
 * <p>高度契约 {@code minY=0, height=256}（canonical 地下世界 256 高、{@code underworld_y_offset=120}）。
 * `buildTerrain`：canonical {@code generateNetherTerrain}(0..127) → {@code adr} Underworld 地层（{@code applyStrata}）→ 256 高写入。
 * 版本/群系/资源装饰、建门与维度进入返回为后续链段（未接入）。
 */
public final class MiteUnderworldChunkGenerator extends ChunkGenerator {
	public static final int MIN_Y = 0;
	public static final int GEN_DEPTH = 256;
	/** generateNetherTerrain以y<32-8填水，adr随后整体抬高120。API返回绝对水面高度。 */
	public static final int SEA_LEVEL = 32 - 8 + 120;
	/** canonical {@code abw.Y_OFFSET_FOR_UNDERWORLD}。 */
	// O-026 项 11 引证（canonical 行号）：abw.java:99 `public static final int Y_OFFSET_FOR_UNDERWORLD = 120;`
	// （另 abw.java:183 `… ? 120 : 0;`）；水位算式 32-8 的 canonical 出处 = ChunkProviderUnderworld.java:69
	// `byte var5 = 32;` + :104 `if (var11*8+var30 < var5 - 8)`（即 y<24）⇒ 24+120 = 144 ✓。
	// 256 高由 adr.java:180（`… : 256 - y_offset`）与 :192（`var8 > 255 - num_bedrock_blocks`）佐证。
	public static final int UNDERWORLD_Y_OFFSET = 120;

	public static final MapCodec<MiteUnderworldChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
			Codec.LONG.fieldOf("seed").forGetter(g -> g.seed))
			.apply(inst, MiteUnderworldChunkGenerator::new));

	private final long seed;

	// canonical {@code ChunkProviderUnderworld:44-64}：hellRNG 属于 **provider 本身**，而不是某个被装饰
	// 区块、也不是"最近一次生成的那个区块"。地形回调（{@code d}）与 population 回调（{@code a}）必须
	// 连续消费同一条流，故这里按世界单例持有 provider 实例。预览查询（getBaseHeight/getBaseColumn）
	// 使用各自独立的临时实例，不得重置这条活动流。
	private MiteUnderworldGenerator providerGenerator;
	private Object providerWorld;
	private long providerSeed;
	private final MiteUnderworldPopulationQueue populationQueue = new MiteUnderworldPopulationQueue();
	private final Map<GenerationChunkHolder, Map<ChunkStatus, PublicationContext>> publicationContexts = new IdentityHashMap<>();
	private final List<WeakReference<GenerationChunkHolder>> arrivedHolders = new ArrayList<>();

	/** Captured synchronously by holder posthook; never resolves a turn by coordinate. */
	public static final class PublicationContext {
		private volatile MiteUnderworldPopulationQueue.Ticket ticket;
		private volatile ChunkAccess arrival;
		private Throwable failure;
		private PublicationContext(MiteUnderworldPopulationQueue.Ticket ticket) { this.ticket = ticket; }
	}

	public MiteUnderworldChunkGenerator(BiomeSource biomeSource, long seed) {
		super(biomeSource);
		this.seed = seed;
	}

	private static ChunkAccess populationIdentity(ChunkAccess chunk) {
		return chunk instanceof net.minecraft.world.level.chunk.ImposterProtoChunk imposter
				? ((com.mite.mixin.ImposterProtoChunkAccessor) imposter).mite$wrapped() : chunk;
	}

	private CompletableFuture<ChunkAccess> enqueueTerrainTurn(ChunkAccess chunk, Supplier<ChunkAccess> terrainWork) {
		MiteUnderworldPopulationQueue.Ticket ticket = this.populationQueue.create(populationIdentity(chunk));
		ticket.start(() -> CompletableFuture.completedFuture(terrainWork.get()), Util.backgroundExecutor());
		return ticket.ready().thenApply(ignored -> chunk);
	}

	/** A holder is one resident epoch, including pendingUnloads resurrection and Proto-to-FULL conversion. */
	private synchronized boolean hasArrived(GenerationChunkHolder holder) {
		this.arrivedHolders.removeIf(reference -> reference.get() == null);
		for (WeakReference<GenerationChunkHolder> reference : this.arrivedHolders) if (reference.get() == holder) return true;
		return false;
	}

	private synchronized void markArrived(GenerationChunkHolder holder) {
		if (!this.hasArrived(holder)) this.arrivedHolders.add(new WeakReference<>(holder));
	}

	/** Called synchronously at ChunkMap.applyStep return, before holder posthook captures context. */
	public CompletableFuture<ChunkAccess> prepareTerrainPublication(CompletableFuture<ChunkAccess> original,
			GenerationChunkHolder holder, ChunkStatus status, net.minecraft.server.level.ServerLevel level,
			net.minecraft.server.level.ChunkMap chunkMap, StaticCache2D<GenerationChunkHolder> cache) {
		ChunkAccess parent = status == ChunkStatus.EMPTY ? null : holder.getChunkIfPresentUnchecked(status.getParent());
		MiteUnderworldPopulationQueue.Ticket generated = parent == null || this.hasArrived(holder)
				? null : this.populationQueue.find(populationIdentity(parent));
		PublicationContext context = new PublicationContext(generated);
		synchronized (this) {
			Map<ChunkStatus, PublicationContext> contexts = this.publicationContexts.computeIfAbsent(holder, ignored -> new IdentityHashMap<>());
			if (contexts.putIfAbsent(status, context) != null) throw new IllegalStateException("Duplicate holder publication context");
		}
		return original.thenCompose(arrival -> {
			if (status == ChunkStatus.EMPTY && arrival.getPersistedStatus().isBefore(ChunkStatus.TERRAIN))
				return CompletableFuture.completedFuture(arrival);
			if (!MiteBlockDomain.isChunkWithinBlockDomain(arrival.getPos().x(), arrival.getPos().z()))
				return CompletableFuture.completedFuture(arrival);
			ChunkAccess identity = populationIdentity(arrival);
			MiteUnderworldPopulationQueue.Ticket ticket;
			boolean loaded;
			Throwable priorFailure;
			synchronized (this) {
				if (this.hasArrived(holder)) {
					if (context.ticket != null) return CompletableFuture.failedFuture(
							new IllegalStateException("Already-arrived holder attempted new terrain work"));
					return CompletableFuture.completedFuture(arrival);
				}
				ticket = this.populationQueue.find(identity);
				loaded = ticket == null;
				if (loaded) ticket = this.populationQueue.create(identity);
				context.ticket = ticket;
				context.arrival = arrival;
				priorFailure = context.failure;
			}
			if (priorFailure != null) ticket.finish(priorFailure);
			if (loaded) ticket.start(() -> CompletableFuture.completedFuture(null), Util.backgroundExecutor());
			MiteUnderworldPopulationQueue.Ticket exact = ticket;
			return exact.guard(exact.ready().thenApplyAsync(ignored -> {
				// Loading steps may have radius zero. Probe resident holders, never request loading.
				StaticCache2D<GenerationChunkHolder> residents = StaticCache2D.create(arrival.getPos().x(), arrival.getPos().z(), 2, (x, z) -> {
					GenerationChunkHolder resident = chunkMap.getUpdatingChunkIfPresent(ChunkPos.pack(x, z));
					if (resident != null) return resident;
					if (cache.contains(x, z)) return cache.get(x, z);
					return new GenerationChunkHolder(new ChunkPos(x, z)) {
						@Override protected void addSaveDependency(CompletableFuture<?> dependency) {
							throw new IllegalStateException("Absent resident holder must never be scheduled");
						}
						@Override public int getTicketLevel() { return Integer.MAX_VALUE; }
						@Override public int getQueueLevel() { return Integer.MAX_VALUE; }
					};
				});
				this.onTerrainReadyBeforePublication(identity, level, residents);
				// Completing a holder future may synchronously reenter a later status before posthook runs.
				// Record delivered availability now; the exact ticket still gates actual publication.
				this.markArrived(holder);
				return arrival;
			// Must run on the chunk-source main-thread executor: a server-thread caller blocked in
			// ServerChunkCache.getChunk (e.g. portal destination search) only drains that queue, so
			// scheduling on level.getServer() deadlocks the server thread (2026-11-11 jstack).
			}, ((com.mite.mixin.ChunkMapAccessor) chunkMap).mite$mainThreadExecutor()));
		}).whenComplete((arrival, failure) -> {
			if (failure != null && context.ticket != null) context.ticket.finish(failure);
		});
	}

	/** Capture synchronously even when original chunk work has not completed or assigned a ticket. */
	public synchronized PublicationContext takePopulationPublication(GenerationChunkHolder holder, ChunkStatus status) {
		Map<ChunkStatus, PublicationContext> contexts = this.publicationContexts.get(holder);
		if (contexts == null) return null;
		PublicationContext context = contexts.remove(status);
		if (contexts.isEmpty()) this.publicationContexts.remove(holder);
		return context;
	}

	/** Observe holder publication success or failure; never consult current position/identity queue state. */
	public void finishPopulationPublication(PublicationContext context, GenerationChunkHolder holder, Throwable failure) {
		if (context == null) return;
		MiteUnderworldPopulationQueue.Ticket exact;
		synchronized (this) {
			if (failure != null && context.failure == null) context.failure = failure;
			exact = context.ticket;
		}
		if (exact != null) exact.finish(failure);
	}

	/** Runs the canonical callback before TERRAIN publication can start dependent FEATURES work. */
	public void onTerrainReadyBeforePublication(ChunkAccess chunk, net.minecraft.server.level.ServerLevel level,
			StaticCache2D<GenerationChunkHolder> cache) {
		MiteUnderworldPopulationDispatcher.onChunkAvailable(new MiteUnderworldPopulationDispatcher.Access() {
				private ChunkAccess terrainChunk(int x, int z) {
					if (x == chunk.getPos().x() && z == chunk.getPos().z()) return chunk;
					if (chunk.getPos().getChessboardDistance(x, z) > 1) return null;
					GenerationChunkHolder resident = cache.get(x, z);
					ChunkAccess ready = resident.getChunkIfPresentUnchecked(ChunkStatus.TERRAIN);
					if (ready == null) {
						ready = resident.getChunkIfPresentUnchecked(ChunkStatus.EMPTY);
						if (ready != null && ready.getPersistedStatus().isBefore(ChunkStatus.TERRAIN)) ready = null;
					}
					return ready instanceof net.minecraft.world.level.chunk.ImposterProtoChunk imposter
							? ((com.mite.mixin.ImposterProtoChunkAccessor) imposter).mite$wrapped() : ready;
				}

				@Override public boolean hasChunk(int x, int z) { return this.terrainChunk(x, z) != null; }
				@Override public boolean isPopulated(int x, int z) {
					ChunkAccess target = this.terrainChunk(x, z);
					return target != null && MiteChunkFlags.isUnderworldPopulated(target);
				}
				@Override public void markPopulated(int x, int z) {
					ChunkAccess target = this.terrainChunk(x, z);
					if (target == null) throw new IllegalStateException("R196 population target vanished before marking");
					MiteChunkFlags.markUnderworldPopulated(target);
				}
				@Override public void populate(int x, int z) {
					ChunkAccess target = this.terrainChunk(x, z);
					if (target == null) throw new IllegalStateException("R196 population target vanished before callback");
					MiteUnderworldPopulationRegion region = new MiteUnderworldPopulationRegion(level, cache,
							ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES), target, chunk);
					MiteUnderworldChunkGenerator.this.populateUnderworld(region, target, x, z);
				}
				@Override public void populationFinished(int x, int z) {
					ChunkAccess target = this.terrainChunk(x, z);
					if (target == null) throw new IllegalStateException("R196 population target vanished before finish");
					target.markUnsaved();
				}
			}, chunk.getPos().x(), chunk.getPos().z());
	}

	public long seed() {
		return this.seed;
	}
	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	/**
	 * 只在持有本生成器的串行 terrain/population turn 时调用（{@link #buildTerrain} 与 R196 population callback）。
	 * 首次调用即等价于 canonical 的 provider 构造（{@code :44-64}：{@code new Random(seed)} + 18 组噪声消费）；
	 * 之后跨区块、跨回调一律复用，与 canonical 的"provider 生命周期内一条 hellRNG"一致。
	 */
	private MiteUnderworldGenerator providerGenerator(Object world, long worldSeed) {
		if (this.providerGenerator == null) {
			this.providerWorld = world;
			this.providerSeed = worldSeed;
			this.providerGenerator = new MiteUnderworldGenerator(worldSeed, UNDERWORLD_Y_OFFSET,
					MiteWorldRng.requireInitialized());
		} else if (this.providerSeed != worldSeed
				|| (world != null && this.providerWorld != null && this.providerWorld != world)) {
			throw new IllegalStateException("R196 Underworld provider cannot be shared across live worlds or seeds");
		}
		return this.providerGenerator;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
			StructureManager structureManager, BiomeManager biomeManager, WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		if (chunk == null) {
			throw new IllegalArgumentException("MiteUnderworldChunkGenerator: chunk is null");
		}
		int cx = chunk.getPos().x();
		int cz = chunk.getPos().z();
		if (!MiteBlockDomain.isChunkWithinBlockDomain(cx, cz)) {
			Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
			return CompletableFuture.completedFuture(chunk);
		}
		long worldSeed = randomState != null ? randomState.seed() : this.seed;
		return this.enqueueTerrainTurn(chunk, () -> {
			MiteRngTables rng = MiteWorldRng.requireInitialized();
			long hashedSeed = MiteUnderworldGenerator.hashSeed(worldSeed);
			MiteUnderworldGenerator gen = this.providerGenerator(
					carverBiomeRegion != null ? carverBiomeRegion.getLevel() : null, worldSeed);
			byte[] terrain = new byte[16 * 16 * 128];
			gen.generateChunk(cx, cz, terrain);
			byte[] strata = gen.applyStrata(cx, cz, terrain, hashedSeed, rng);
			this.writeChunk(chunk, cx, cz, strata);
			return chunk;
		});
	}

	private void writeChunk(ChunkAccess chunk, int cx, int cz, byte[] strata) {
		if (chunk.isOutsideBuildHeight(MIN_Y) || chunk.isOutsideBuildHeight(GEN_DEPTH - 1)) {
			throw new IllegalArgumentException("MiteUnderworldChunkGenerator: y 0..255 not within build height");
		}
		// 直写区段（同原版 NoiseBasedChunkGenerator.doFill 与 MiteChunkArrayWriter）：地形阶段 ProtoChunk 尚无光照
		// 工作（status < INITIALIZE_LIGHT），只跟踪下方重新 prime 的两张 WG 高度图，逐块 ProtoChunk.setBlockState
		// 的高度图/锁/新建 BlockPos 开销是多余的；区段方块计数由 LevelChunkSection.setBlockState 自行维护。
		// 全空气区段写空气是空操作，直接跳过。写入结果与逐块路径逐格相同。
		int sectionCount = GEN_DEPTH >> 4;
		net.minecraft.world.level.chunk.LevelChunkSection[] sections = new net.minecraft.world.level.chunk.LevelChunkSection[sectionCount];
		for (int s = 0; s < sectionCount; s++) {
			sections[s] = chunk.getSection(chunk.getSectionIndex(MIN_Y + (s << 4)));
			sections[s].acquire();
		}
		try {
			for (int x = 0; x < 16; x++) {
				for (int z = 0; z < 16; z++) {
					int base = (x * 16 + z) * 256;
					for (int y = 0; y < GEN_DEPTH; y++) {
						BlockState state = MiteChunkBlockCodec.state(strata[base + y]);
						net.minecraft.world.level.chunk.LevelChunkSection section = sections[y >> 4];
						if (state.isAir() && section.hasOnlyAir()) continue;
						section.setBlockState(x, y & 15, z, state, false);
					}
				}
			}
		} finally {
			for (int s = 0; s < sectionCount; s++) sections[s].release();
		}
		Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
	}

	@Override
	public int getGenDepth() {
		return GEN_DEPTH;
	}

	@Override
	public int getSeaLevel() {
		return SEA_LEVEL;
	}

	@Override
	public int getMinY() {
		return MIN_Y;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		byte[] strata = column(randomState, x, z);
		int base = ((x & 15) * 16 + (z & 15)) * GEN_DEPTH;
		for (int y = GEN_DEPTH - 1; y >= 0; y--) {
			if (type.isOpaque().test(MiteChunkBlockCodec.state(strata[base + y]))) {
				return y + 1;
			}
		}
		return 0;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		byte[] strata = column(randomState, x, z);
		int base = ((x & 15) * 16 + (z & 15)) * GEN_DEPTH;
		BlockState[] col = new BlockState[GEN_DEPTH];
		for (int y = 0; y < GEN_DEPTH; y++) {
			col[y] = MiteChunkBlockCodec.state(strata[base + y]);
		}
		return new NoiseColumn(MIN_Y, col);
	}

	/** 单列查询：按 (x>>4, z>>4) 重建整块 256 高地层，再取列；与 {@code buildTerrain} 同源（确定性）。 */
	private byte[] column(RandomState randomState, int x, int z) {
		if (!MiteBlockDomain.isChunkWithinBlockDomain(x >> 4, z >> 4)) return new byte[16 * 16 * GEN_DEPTH];
		long worldSeed = randomState != null ? randomState.seed() : this.seed;
		MiteRngTables rng = MiteWorldRng.requireInitialized();
		long hashedSeed = MiteUnderworldGenerator.hashSeed(worldSeed);
		MiteUnderworldGenerator gen = new MiteUnderworldGenerator(worldSeed, UNDERWORLD_Y_OFFSET, rng);
		byte[] terrain = new byte[16 * 16 * 128];
		gen.generateChunk(x >> 4, z >> 4, terrain);
		return gen.applyStrata(x >> 4, z >> 4, terrain, hashedSeed, rng);
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	/**
	 * Canonical ChunkProviderUnderworld:299-314 / BiomeGenUnderworld:18-20:
	 * one prepublication callback, provider-RNG dungeons then independent mycelium then world.s decoration.
	 */
	private void populateUnderworld(net.minecraft.world.level.WorldGenLevel level, ChunkAccess target, int chunkX, int chunkZ) {
		MiteFallingPhysics.beginInstant();
		// E-03 补充：地下世界 population（地下城 +8 偏移、菌丝、acu 矿脉）合法读相邻区块；只静默 26.3 越区日志。
		MiteR196PopulationReads.begin();
		try {
			long worldSeed = level.getSeed();
			java.util.Random hellRNG = this.providerGenerator(level.getLevel(), worldSeed).currentRandom();
			MiteUnderworldDungeon.DungeonBlocks dungeon = MiteUnderworldDungeon.of(level);
			for (int i = 0; i < 16; i++) {
				int x = chunkX * 16 + hellRNG.nextInt(16) + 8;
				int y = hellRNG.nextInt(32) + 20 + UNDERWORLD_Y_OFFSET;
				int z = chunkZ * 16 + hellRNG.nextInt(16) + 8;
				MiteUnderworldDungeon.generate(dungeon, hellRNG, x, y, z);
			}
			// BiomeGenUnderworld:23-63 owns a separate per-post Random; mark the selected population target.
			MiteUnderworldMycelium.placeMycelium(level, target, chunkX * 16, chunkZ * 16,
					MiteUnderworldGenerator.hashSeed(worldSeed));
			// acu:73-74 reseeds and advances the actual ServerLevel world.s, not WorldGenRegion's positional RNG.
			MiteOreWorldAdapter.decorateUnderworld(level, chunkX, chunkZ,
					MiteWorldRandomSource.requireJavaRandom(level.getLevel().getRandom()));
		} finally {
			MiteR196PopulationReads.end();
			MiteFallingPhysics.endInstant();
		}
	}

	/** R196 underworld decoration completes in the prepublication callback; FEATURES must not repeat it. */
	@Override
	public void applyBiomeDecoration(net.minecraft.world.level.WorldGenLevel level, ChunkAccess chunk,
			StructureManager structureManager) {
	}

	@Override
	public void addDebugScreenInfo(List<String> lines, RandomState randomState, BlockPos pos, SamplerContext samplerContext) {
	}
}
