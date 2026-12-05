package com.mite.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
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

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * S1-066 专用主世界生成器桥（26.3 真实 {@link ChunkGenerator}）：只实现 {@code buildTerrain} 走 MITE 结构前数组链，
 * **不调用**现代 {@code NoiseBasedChunkGenerator}/{@code doFill}/{@code buildSurface}/{@code generateCarvers} 尾。
 * 未注册 codec/world preset、不挂事件、不迁移用户存档。
 *
 * <p>版本来源受控：构造即 {@link MiteReleaseData#requireKnown()}（unknown 抛出，**不默认 196**，**写前拒绝**）。
 * One generator-scoped {@link MiteOverworldGenerationContext} retains canonical network caches.
 * Terrain, column probes and decorator stub queries all use the same serial callback boundary.
 * 高度契约 {@code minY=0, height=128}；结构前输出保留 pending（结构后阶段输入）。
 *
 * <p>{@code codec()} **已注册**（CODEC 字段 {@code release/release_origin/cobweb_seed}；2026-10-16 F1-027 更正旧注释
 * 「占位（未注册）」）；{@code getBaseHeight}/{@code getBaseColumn} 明确不支持而非猜；
 * {@code spawnOriginalMobs} 空实现。**结构实际放置 aet:461-466 已接入**（{@code applyBiomeDecoration:188-216}
 * 装饰阶段：{@code populateStructures} → 湖泊 → 地下城）；
 * <189 pending 保存 / 事件 均**不在本段**；{@code aet:295-300} 是结构**准备**（{@code ain} 不写 byte[] 为原行为）；
 * **>=189 pending 砂塌落已接入**（{@link #performSandFalls}，canonical {@code aet:302-304}）。
 */
public final class MiteOverworldChunkGenerator extends ChunkGenerator {
	/** 高度契约（本段）：绝对 y 0..127。 */
	public static final int MIN_Y = 0;
	public static final int GEN_DEPTH = 128;

	/** 真实现代 codec（worldgen 接入）：biome_source + seed + worldType + release(raw/origin) + cobwebSeed。 */
	public static final MapCodec<MiteOverworldChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
			Codec.LONG.fieldOf("seed").forGetter(g -> g.seed),
			Codec.STRING.fieldOf("world_type").forGetter(g -> g.worldType.name()),
			Codec.INT.fieldOf("release").forGetter(g -> g.release.rawRelease()),
			Codec.STRING.fieldOf("release_origin").forGetter(g -> g.release.origin()),
			Codec.LONG.fieldOf("cobweb_seed").forGetter(g -> g.cobwebSeed))
			.apply(inst, MiteOverworldChunkGenerator::new));

	private final long seed;
	private final MiteBiomeSampler.WorldType worldType;
	private MiteReleaseData release;
	private int earliest;
	private final MiteCobwebPlacer cobweb;
	private final long cobwebSeed;
	private MiteStructurePreparationService preparation;
	/** aet:25 owns one network/cache for this world generator; all mutable context access is serial. */
	private final Object generationLock = new Object();
	private MiteOverworldGenerationContext generationContext;
	private long generationContextSeed;

	/**
	 * canonical {@code aet:461-528}：结构 → 湖 → 地牢 → 群系装饰 → 初始生物 共用**同一个** population
	 * {@code java.util.Random}（{@code aet.this.k}）。现代把 population 与 SPAWN 拆成两个阶段、两处回调，
	 * 故按区块把装饰结束时的随机源交接给 {@link #spawnOriginalMobs}；上限 4096 条防泄漏，
	 * 超限时按 FIFO 丢弃（丢弃只影响未调用的 SPAWN 阶段，随机流退化为旧行为，不再是静默近似）。
	 */
	private final java.util.Map<Long, java.util.Random> populationRandoms = java.util.Collections
			.synchronizedMap(new java.util.LinkedHashMap<>(64, 0.75F, false) {
				@Override protected boolean removeEldestEntry(java.util.Map.Entry<Long, java.util.Random> eldest) {
					return this.size() > 4096;
				}
			});

	public MiteOverworldChunkGenerator(BiomeSource biomeSource, long seed, MiteBiomeSampler.WorldType worldType,
			MiteReleaseData release, MiteCobwebPlacer cobweb) {
		this(biomeSource, seed, worldType, release, cobweb, null);
	}

	/**
	 * 受控显式准备桥构造：传入真实 {@link MiteStructurePreparationService} 时，{@code buildTerrain} 会在结构前数组生成后、
	 * 写区块前按 Mineshaft→Village→Stronghold→Temple 准备结构。服务身份/种子/worldType 不匹配即抛错。
	 * 传 {@code null} 保留旧结构前路径（明确开发前置，不冒称完整生成）。
	 */
	public MiteOverworldChunkGenerator(BiomeSource biomeSource, long seed, MiteBiomeSampler.WorldType worldType,
			MiteReleaseData release, MiteCobwebPlacer cobweb, MiteStructurePreparationService preparation) {
		this(biomeSource, seed, worldType, release, cobweb, preparation, 0L);
	}

	/** codec 构造（worldgen 接入）：由 biome_source/seed/world_type/release/origin/cobweb_seed 重建。 */
	public MiteOverworldChunkGenerator(BiomeSource biomeSource, long seed, String worldType, int releaseRaw, String origin, long cobwebSeed) {
		this(biomeSource, seed, MiteBiomeSampler.WorldType.valueOf(worldType), rebuildRelease(releaseRaw, origin), new MiteCobwebPlacer(cobwebSeed), null, cobwebSeed);
	}

	private MiteOverworldChunkGenerator(BiomeSource biomeSource, long seed, MiteBiomeSampler.WorldType worldType, MiteReleaseData release,
			MiteCobwebPlacer cobweb, MiteStructurePreparationService preparation, long cobwebSeed) {
		super(biomeSource);
		if (release == null) {
			throw new IllegalArgumentException("MiteOverworldChunkGenerator: release is null");
		}
		if (cobweb == null) {
			throw new IllegalArgumentException("MiteOverworldChunkGenerator: cobweb source is null");
		}
		if (worldType == null) {
			throw new IllegalArgumentException("MiteOverworldChunkGenerator: worldType is null");
		}
		if (preparation != null) {
			if (preparation.seed() != seed) {
				throw new IllegalArgumentException("MiteOverworldChunkGenerator: preparation seed " + preparation.seed() + " != generator seed " + seed);
			}
			if (preparation.worldType() != worldType) {
				throw new IllegalArgumentException("MiteOverworldChunkGenerator: preparation worldType " + preparation.worldType() + " != generator worldType " + worldType);
			}
		}
		this.seed = seed;
		this.worldType = worldType;
		this.release = release;
		// unknown -> requireKnown 抛出（不生成、不写、不默认 196）；fail-fast 于构造，早于任何 ChunkAccess 写入。
		this.earliest = release.requireKnown();
		this.cobweb = cobweb;
		this.preparation = preparation;
		this.cobwebSeed = cobwebSeed;
	}

	/** 由 codec 字段重建受控版本来源：created→196；migrated→保 raw；其余 unknown（requireKnown 抛出）。 */
	private static MiteReleaseData rebuildRelease(int rawRelease, String origin) {
		if (MiteReleaseData.ORIGIN_CREATED.equals(origin)) {
			return MiteReleaseData.createNewR196();
		}
		if (MiteReleaseData.ORIGIN_MIGRATED.equals(origin)) {
			return MiteReleaseData.migrateLegacyPresent(rawRelease);
		}
		return MiteReleaseData.unknown();
	}

	public long seed() {
		return this.seed;
	}

	/** 显式注入：蛛网表来源为世界级共享 RNG（canonical RNG.init 首次初始化），不按 codec cobwebSeed 重播。 */
	private static MiteCobwebPlacer cobwebFor(long worldSeed) {
		return new MiteCobwebPlacer(MiteWorldRng.requireInitialized());
	}

	/**
	 * The context belongs to this generator instance, never a static seed-keyed map.
	 * Callers must finish their context operation in this callback and not retain the context.
	 */
	public <T> T withGenerationContext(long worldSeed, java.util.function.Function<MiteOverworldGenerationContext, T> action) {
		synchronized (this.generationLock) {
			if (this.generationContext == null) {
				this.generationContext = MiteOverworldGenerationContext.fromRelease(worldSeed, this.worldType,
						this.release, cobwebFor(worldSeed));
				this.generationContextSeed = worldSeed;
			} else if (this.generationContextSeed != worldSeed || this.generationContext.earliestRelease() != this.earliest) {
				throw new IllegalStateException("MiteOverworldChunkGenerator: generation context cannot be rebound to another world seed or release");
			}
			return action.apply(this.generationContext);
		}
	}

	/**
	 * 世界生命周期绑定（owned）：以真实世界来源替换 codec 版本并绑定结构准备服务。
	 * 不比较 codec `this.seed`（preset 可能为 0）；改以**传入真实 worldSeed** 校验服务绑定；release 经 requireKnown（unknown 抛出）
	 * 且**先校验成功再发布状态**（失败不改变已绑定 release/preparation）。
	 */
	public void bindWorld(long worldSeed, MiteReleaseData boundRelease, MiteStructurePreparationService boundPreparation) {
		synchronized (this.generationLock) {
		if (boundRelease == null) {
			throw new IllegalArgumentException("MiteOverworldChunkGenerator.bindWorld: release is null");
		}
		// 先完成全部校验，再进行全局首次初始化与发布：失败绑定不得永久占用首次表。
		int knownEarliest = boundRelease.requireKnown();
		if (boundPreparation != null) {
			if (boundPreparation.seed() != worldSeed) {
				throw new IllegalArgumentException("MiteOverworldChunkGenerator.bindWorld: preparation seed " + boundPreparation.seed() + " != world seed " + worldSeed);
			}
			if (boundPreparation.worldType() != this.worldType) {
				throw new IllegalArgumentException("MiteOverworldChunkGenerator.bindWorld: preparation worldType mismatch");
			}
		}
		if (this.generationContext != null && (this.generationContextSeed != worldSeed
				|| this.generationContext.earliestRelease() != knownEarliest)) {
			throw new IllegalStateException("MiteOverworldChunkGenerator.bindWorld: active generation context belongs to another world seed or release");
		}
		// 校验全部通过后，才由世界生命周期唯一所有者初始化共享 RNG 表来源（canonical RNG.init 首次初始化门禁）。
		MiteWorldRng.initialize(worldSeed);
		this.release = boundRelease;
		this.earliest = knownEarliest;
		this.preparation = boundPreparation;
		}
	}

	public MiteStructurePreparationService preparation() {
		return this.preparation;
	}

	public MiteBiomeSampler.WorldType worldType() {
		return this.worldType;
	}

	/**
	 * Canonical aet:461-465 / ain.a(abw,Random,cx,cz): structure placement
	 * boundary.  Kept separate from terrain so structure RNG is the decoration
	 * RNG supplied by the caller, not a newly invented seed.
	 */
	public boolean populateStructures(net.minecraft.world.level.WorldGenLevel level, int cx, int cz,
			java.util.Random populationRandom) {
		if (this.preparation == null) return false;
		MiteStructureBlockAdapter world = new MiteStructureBlockAdapter(level,
				MiteStructureWorldDay.fromTotalWorldTime(level.getLevel().getGameTime()));
		return this.preparation.populateStructures(world, populationRandom, cx, cz);
	}

	@Override
	public void applyBiomeDecoration(net.minecraft.world.level.WorldGenLevel level, ChunkAccess chunk,
			StructureManager structures) {
		// E-03 补充：R196 aet:452-528 的结构/湖泊/地下城/群系装饰都会合法地读相邻区块（±8 偏移），
		// 整个装饰阶段都在静默作用域内（只跳过 26.3 的越区 ERROR 日志，读写行为不变）。
		MiteR196PopulationReads.begin();
		try {
			this.decorateR196(level, chunk, structures);
		} finally {
			MiteR196PopulationReads.end();
		}
	}

	private void decorateR196(net.minecraft.world.level.WorldGenLevel level, ChunkAccess chunk,
			StructureManager structures) {
		int cx = chunk.getPos().x();
		int cz = chunk.getPos().z();
		java.util.Random population = null;
		if (this.preparation != null) {
			// aet:456-460: world seed -> two odd longs -> chunk population seed.
			java.util.Random seedRandom = new java.util.Random(level.getSeed());
			long xSalt = seedRandom.nextLong() / 2L * 2L + 1L;
			long zSalt = seedRandom.nextLong() / 2L * 2L + 1L;
			java.util.Random random = new java.util.Random((cx * xSalt + cz * zSalt) ^ level.getSeed());
			population = random;
			// aet:461-466 structures; returns aet:460 var11 (village flag).
			// canonical aet:461 外层是 `if (this.q)`（= worldOptions.generateStructures）⇒ 关闭时不调用、也不抽结构用的随机数。
			boolean structuresEnabled = structures == null || structures.shouldGenerateStructures();
			boolean village = structuresEnabled && populateStructures(level, cx, cz, random);
			// aet:468-497: 4 lake attempts on the SAME population random (village-suppressed). No longer a
			// separate placed-feature entry, so the R196 post-structure random stream is preserved.
			MiteLakeGenerator.generateLakes(new MiteLakeWorldAdapter(level), random, cx * 16, cz * 16, village, Math::random);
			// aet:499-503: 8 dungeon attempts on the SAME population random.
			MiteUnderworldDungeon.DungeonBlocks dungeon = MiteUnderworldDungeon.ofOverworld(level);
			for (int i = 0; i < 8; i++) {
				int dx = cx * 16 + random.nextInt(16) + 8;
				int dy = random.nextInt(128);
				int dz = cz * 16 + random.nextInt(16) + 8;
				MiteUnderworldDungeon.generate(dungeon, random, dx, dy, dz);
			}
		}
		// A01-003（canonical aet:506 → acu:72-77 → aet:527-528）：把 population Random 交给群系装饰
		// （矿石/沉积/植被），由 acu:73-74 语义在**同一实例**上 setSeed 后原地消费；装饰结束后该实例的
		// 终态即 canonical this.k 的终态，:265 交接给 spawnOriginalMobs 生成 animal/aquatic。
		if (population != null) {
			MiteOreWorldAdapter.registerDecorationRandom(level, cx, cz, population);
		}
		// Preserve the real 26.3 decoration dispatcher for the already registered
		// MITE ore features after the structure/lake/dungeon phase.
		try {
			super.applyBiomeDecoration(level, chunk, structures);
		} finally {
			// OPT2-02: drop the hand-off entry if no ore feature consumed it (key is never reused).
			MiteOreWorldAdapter.discardDecorationRandom(level, cx, cz);
		}
		MiteSurfaceSnow.finishChunk(level, cx, cz);
		if (population != null) {
			// aet:527-528：紧随群系装饰之后用同一随机流补初始动物/水生动物。
			// A01-003：population 实例已由 MiteOreWorldAdapter.decorateChunk 在 acu:73-74 语义下
			// setSeed 并原地消费全部矿石/沉积/植被随机数 ⇒ 此处取到的即装饰后的终态。
			this.populationRandoms.put(net.minecraft.world.level.ChunkPos.pack(cx, cz), population);
		}
	}

	public int earliestRelease() {
		return this.earliest;
	}

	@Override
	public CompletableFuture<ChunkAccess> createBiomes(RandomState randomState, Blender blender, StructureManager structureManager, ChunkAccess protoChunk) {
		// 绑定真实世界种子：区块群系填充用 RandomState.seed() 的群系 resolver（与地形/列查询/服务同源），
		// 不依赖 preset biome_source.seed。保留 resolver 独占+串行的 LCG 隔离。
		if (randomState != null && this.biomeSource instanceof MiteBiomeSource mbs) {
			protoChunk.fillBiomesFromNoise(mbs.createSeedResolver(randomState.seed()));
			((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) protoChunk).setAttached(MiteBiomeColumns.TYPE,
					mbs.columnIds(randomState.seed(), protoChunk.getPos().x(), protoChunk.getPos().z()));
			return CompletableFuture.completedFuture(protoChunk);
		}
		return super.createBiomes(randomState, blender, structureManager, protoChunk);
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
			StructureManager structureManager, BiomeManager biomeManager, WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		if (chunk == null) {
			throw new IllegalArgumentException("MiteOverworldChunkGenerator: chunk is null");
		}
		return mite$doBuildTerrain(chunk, blender, randomState, structureManager, biomeManager, carverBiomeRegion, possibleBiomes);
	}

	private CompletableFuture<ChunkAccess> mite$doBuildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
			StructureManager structureManager, BiomeManager biomeManager, WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		int cx = chunk.getPos().x();
		int cz = chunk.getPos().z();
		// canonical aet:276-283（`aet.d(x,z)` 开头）+ aei:43（`block_domain_radius = 524288`）：
		// 区块落在 block domain 之外时**直接返回空区块**（不生成地形/结构），主世界 chunk 合法区间 = [-32768, 32767]。
		if (cx < MiteBlockDomain.MIN_CHUNK || cx > MiteBlockDomain.MAX_CHUNK
				|| cz < MiteBlockDomain.MIN_CHUNK || cz > MiteBlockDomain.MAX_CHUNK) {
			return CompletableFuture.completedFuture(chunk);
		}
		byte[] blocks = new byte[MiteChunkArrayWriter.SIZE];
		// aet:25 retains the network for the generator lifetime; one lock protects its RNG and caches.
		long worldSeed = randomState != null ? randomState.seed() : this.seed;
		Map<Integer, Integer> pending = this.withGenerationContext(worldSeed,
				context -> context.generateStructurePreChunk(cx, cz, blocks));
		// 受控显式准备桥：结构前数组生成后、写区块前准备四类结构（顺序 Mineshaft→Village→Stronghold→Temple）。
		// 服务身份/种子/生成失败在此抛出，早于任何写区块与 pending 发布；本阶段不修改 blocks 数组。
		// canonical aet:295-300 外层同样是 `if (this.q)`（= worldOptions.generateStructures）⇒ 关闭时不准备结构。
		if (this.preparation != null && (structureManager == null || structureManager.shouldGenerateStructures())) {
			this.preparation.prepareStructures(cx, cz);
		}
		// canonical aet:302-304：>=189 时先执行 pending 砂塌落并清空；<189 则把 pending 传给区块（见 :315-317）。
		// 注意：aet:295-300（经 aer→ain.a(abw,int,int,int,int,byte[])）是**结构准备**，ain 不写 byte[] 是原行为；
		// 实际结构**放置**入口 = aet:461-466 → **已接入**：applyBiomeDecoration:188-216 在**同一 populationRandom**
		// 上顺序执行 populateStructures → 4 次湖泊（aet:468-497）→ 8 次地下城（aet:499-503）。
		// （2026-10-16 F1-027 更正：旧注释「尚未接入」已过时，放置链在装饰阶段。）
		if (this.earliest >= 189) {
			performSandFalls(pending, blocks);
			pending = Collections.emptyMap();
		}
		// 写入前校验（目标坐标/高度/all-id）不通过即抛出且零写入；只有写入成功才发布 pending。
		MiteChunkArrayWriter.write(carverBiomeRegion, chunk, cx, cz, blocks);
		// canonical `aet:315-317`/`aee:468-478,646-655`：剩余 pending 转交**区块**（`adr`）承载，
		// 由 `PendingSandFallsMixin` 在区块后阶段 decode→apply→`removeAttached` 消费并清除 ⇒ 无跨区块累积。
		// （旧的生成器实例镜像 `pendingByChunk` 已删除：全树无消费者且随生成区块**无限增长**，见 2026-10-15 批次十五。）
		if (!pending.isEmpty()) {
			((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) chunk).setAttached(MitePendingSandFalls.TYPE,
					MitePendingSandFalls.encode(pending));
		}
		return CompletableFuture.completedFuture(chunk);
	}

	/**
	 * canonical {@code aet.performSandFalls:586-620}：对每个 pending {@code (xzIndex,y)}，若该处为沙，
	 * 统计向上连续沙柱，再整体下移直到落在非空气且非蛛网方块上（自底向上填充，超出部分置空气）。
	 *
	 * 原洞穴输出只包含可处理高度；不额外跳过canonical未跳过的输入。
	 */
	private static void performSandFalls(Map<Integer, Integer> pending, byte[] blocks) {
		if (pending.isEmpty()) {
			return;
		}
		byte sand = (byte) MiteChunkBlockCodec.SAND;
		byte web = (byte) MiteChunkBlockCodec.COBWEB;
		for (Map.Entry<Integer, Integer> entry : pending.entrySet()) {
			int xzIndex = entry.getKey();
			int y = entry.getValue();
			int localX = xzIndex % 16;
			int localZ = xzIndex / 16;
			int base = (localX * 16 + localZ) * 128; // localX << 11 | localZ << 7
			int index = base + y;
			if (blocks[index] != sand) {
				continue;
			}
			int numSand = 1;
			while (blocks[++index] == sand) {
				numSand++;
			}
			int maxY = y + numSand - 1;
			while (true) {
				int below = blocks[base + y - 1];
				if (below != 0 && below != web) {
					y--;
					while (++y <= maxY) {
						numSand--;
						blocks[base + y] = numSand < 0 ? 0 : sand;
					}
					break;
				}
				y--;
			}
		}
	}

	/**
	 * 生成器实例级 pending 镜像**已删除**（2026-10-15 批次十五，01 已登记项「`pending_sand_falls` 内存镜像无消费者」）：
	 * canonical 的规范承载 = **区块**附件（{@code aet:315-317} 把剩余 pending 转给 {@code adr}，
	 * {@code aee:468-478,646-655} 在其后阶段处理并清除）；端口同构 = {@code MitePendingSandFalls} 附件 +
	 * {@code PendingSandFallsMixin}（decode → apply → {@code removeAttached}）。
	 * 旧镜像的 {@code pendingFor}/{@code takePending}/{@code hasPending}/{@code pendingChunkCount} 在**全树无调用方**
	 * 且按生成区块无限增长（每区块一份 {@code HashMap}）⇒ 删除以消除无界增长（非静默：此前已登记，本次按其续接点「不消费则删除」执行）。
	 */

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	/**
	 * canonical {@code aet:527-528}：population 末尾按 R196 规则补齐初始动物 / 水生动物
	 * （{@code aci.performWorldGenSpawning(animal)} + {@code (aquatic)}）。
	 *
	 * <p>随机源：canonical 用 {@code this.k}（chunk provider 的 population 随机源）。端口取
	 * The completed decoration Random is handed to this stage; fallback uses the legacy decoration seed.
	 * animals_spawned is stored on each actual destination chunk, shared by animal and aquatic passes.
	 */
	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
		ChunkPos center = region.getCenter();
		// canonical aet:527-528 用 population 末尾的**同一个** this.k；现代把 SPAWN 拆成独立阶段，
		// 故从装饰阶段交接过来的随机源继续消费（缺失时才退回按种子重建，避免旧行为静默）。
		java.util.Random population = this.populationRandoms.remove(ChunkPos.pack(center.x(), center.z()));
		net.minecraft.util.RandomSource random;
		if (population != null) {
			random = new MiteLegacyRandomSource(population);
		} else {
			net.minecraft.world.level.levelgen.WorldgenRandom fallback =
					new net.minecraft.world.level.levelgen.WorldgenRandom(
							new net.minecraft.world.level.levelgen.LegacyRandomSource(region.getSeed()));
			fallback.setDecorationSeed(region.getSeed(), center.getMinBlockX(), center.getMinBlockZ());
			random = fallback;
		}

		BlockPos biomeProbe = new BlockPos(center.getMinBlockX() + 16, region.getMaxY(), center.getMinBlockZ() + 16);
		MiteR196PopulationReads.begin();
		try {
			MiteWorldGenSpawning.performWorldGenSpawning(region, MiteWorldGenSpawning.Type.ANIMAL,
					center.getMinBlockX() + 8, center.getMinBlockZ() + 8, 16, 16, random, biomeProbe);
			MiteWorldGenSpawning.performWorldGenSpawning(region, MiteWorldGenSpawning.Type.AQUATIC,
					center.getMinBlockX() + 8, center.getMinBlockZ() + 8, 16, 16, random, biomeProbe);
		} finally {
			MiteR196PopulationReads.end();
		}
	}

	@Override
	public int getGenDepth() {
		return GEN_DEPTH;
	}

	// O-026 项 10 引证（canonical 行号）：海平面 = aet.java:180 `byte var5 = 63;`（水面判定见 aet.java:218/220/250）；
	// MIN_Y=0 / GEN_DEPTH=128 对应 aet.java:208 `for (int var16 = 127; var16 >= 0; var16--)` 与 :209 的 `*128` 索引
	// （canonical 为隐式契约、无具名常量 ⇒ 本类常量为端口侧契约名）。
	@Override
	public int getSeaLevel() {
		return 63;
	}

	@Override
	public int getMinY() {
		return MIN_Y;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		byte[] blocks = new byte[MiteChunkArrayWriter.SIZE];
		long worldSeed = randomState != null ? randomState.seed() : this.seed;
		Map<Integer, Integer> pending = this.withGenerationContext(worldSeed,
				context -> context.generateStructurePreChunk(x >> 4, z >> 4, blocks));
		if (this.earliest >= 189) performSandFalls(pending, blocks);
		int lx = x & 15;
		int lz = z & 15;
		for (int y = GEN_DEPTH - 1; y >= 0; y--) {
			BlockState state = MiteChunkBlockCodec.stateForOverworld(blocks[(lx * 16 + lz) * 128 + y]);
			if (type.isOpaque().test(state)) {
				return y + 1;
			}
		}
		return 0;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		byte[] blocks = new byte[MiteChunkArrayWriter.SIZE];
		long worldSeed = randomState != null ? randomState.seed() : this.seed;
		Map<Integer, Integer> pending = this.withGenerationContext(worldSeed,
				context -> context.generateStructurePreChunk(x >> 4, z >> 4, blocks));
		if (this.earliest >= 189) performSandFalls(pending, blocks);
		int lx = x & 15;
		int lz = z & 15;
		BlockState[] column = new BlockState[GEN_DEPTH];
		for (int y = 0; y < GEN_DEPTH; y++) {
			column[y] = MiteChunkBlockCodec.stateForOverworld(blocks[(lx * 16 + lz) * 128 + y]);
		}
		return new NoiseColumn(MIN_Y, column);
	}

	@Override
	public void addDebugScreenInfo(List<String> lines, RandomState randomState, BlockPos pos, SamplerContext samplerContext) {
		// 无调试信息。
	}
}
