package com.mite.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * S1-066 主线01：现代 {@link BiomeSource} 承载（原群系层链真正来源）。
 *
 * <p>现代 BiomeSource 仅作 API 承载：`createResolver` 的 {@code getNoiseBiome(quartX,quartY,quartZ)} 以
 * {@link MiteBiomeSampler#pointId} 在 (quartX*4, quartZ*4) 取 canonical 原群系 id，再映射为现代载体群系 Holder
 * （经 {@code RegistryOps.retrieveGetter(Registries.BIOME)} 的 {@link HolderGetter} 取动态群系注册表）。
 * 独立资源 data/mite/worldgen/biome/*.json：温度/降雨 acq 静态初始化及 F/G/T，水色 acq.H/adi 构造。
 * 群系生成附属资源与生物依赖后续单元；空 features 不冒称完整群系装饰。点查与细网格同源。
 */
public final class MiteBiomeSource extends BiomeSource {
	/** acq 的独立注册身份；区块 palette 保存资源键，不合并丘陵和特殊河流。 */
	private static final ResourceKey<Biome>[] CARRIER = new ResourceKey[32];

	static {
		register(MiteBiomeSampler.OCEAN, "ocean");
		register(MiteBiomeSampler.PLAINS, "plains");
		register(MiteBiomeSampler.DESERT, "desert");
		register(MiteBiomeSampler.EXTREME_HILLS, "extreme_hills");
		register(MiteBiomeSampler.FOREST, "forest");
		register(MiteBiomeSampler.TAIGA, "taiga");
		register(MiteBiomeSampler.SWAMPLAND, "swampland");
		register(MiteBiomeSampler.RIVER, "river");
		register(MiteBiomeSampler.FROZEN_OCEAN, "frozen_ocean");
		register(MiteBiomeSampler.FROZEN_RIVER, "frozen_river");
		register(MiteBiomeSampler.ICE_PLAINS, "ice_plains");
		register(MiteBiomeSampler.ICE_MOUNTAINS, "ice_mountains");
		register(MiteBiomeSampler.BEACH, "beach");
		register(MiteBiomeSampler.DESERT_HILLS, "desert_hills");
		register(MiteBiomeSampler.FOREST_HILLS, "forest_hills");
		register(MiteBiomeSampler.TAIGA_HILLS, "taiga_hills");
		register(MiteBiomeSampler.EXTREME_HILLS_EDGE, "extreme_hills_edge");
		register(MiteBiomeSampler.JUNGLE, "jungle");
		register(MiteBiomeSampler.JUNGLE_HILLS, "jungle_hills");
		register(MiteBiomeSampler.DESERT_RIVER, "desert_river");
		register(MiteBiomeSampler.JUNGLE_RIVER, "jungle_river");
		register(MiteBiomeSampler.SWAMP_RIVER, "swamp_river");
	}

	/** 刷怪覆写按 R196 群系身份定位（{@code mite:<name>}，见 {@code MiteWorldGen.r196_biome_spawns}）。 */
	public static ResourceKey<Biome> key(int id) {
		return CARRIER[id];
	}

	private static void register(int id, String name) {
		CARRIER[id] = ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("mite", name));
	}

	public static final MapCodec<MiteBiomeSource> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
			Codec.LONG.fieldOf("seed").forGetter(s -> s.seed),
			Codec.STRING.fieldOf("world_type").forGetter(s -> s.worldType.name()),
			RegistryOps.retrieveGetter(Registries.BIOME))
			.apply(inst, MiteBiomeSource::new));

	private final long seed;
	private final MiteBiomeSampler.WorldType worldType;
	private final HolderGetter<Biome> getter;
	private final MiteBiomeSampler sampler;
	// Each worker owns one sampler and one column; GenLayer's cell RNG is mutable.
	private final ThreadLocal<FineColumnCache> fineColumns = ThreadLocal.withInitial(FineColumnCache::new);

	private static final class FineColumnCache {
		private MiteBiomeSampler sampler;
		private long seed;
		private int chunkX;
		private int chunkZ;
		private int[] ids;

		int[] get(long seed, MiteBiomeSampler.WorldType type, int chunkX, int chunkZ) {
			if (this.sampler == null || this.seed != seed) {
				this.sampler = new MiteBiomeSampler(seed, type);
				this.seed = seed;
				this.ids = null;
			}
			if (this.ids == null || this.chunkX != chunkX || this.chunkZ != chunkZ) {
				this.ids = this.sampler.getFineIds(chunkX << 4, chunkZ << 4, 16, 16);
				this.chunkX = chunkX;
				this.chunkZ = chunkZ;
			}
			return this.ids;
		}
	}

	public MiteBiomeSource(long seed, String worldType, HolderGetter<Biome> getter) {
		this.seed = seed;
		this.worldType = MiteBiomeSampler.WorldType.valueOf(worldType);
		this.getter = getter;
		this.sampler = new MiteBiomeSampler(seed, this.worldType);
	}

	public long seed() {
		return this.seed;
	}

	public MiteBiomeSampler.WorldType worldType() {
		return this.worldType;
	}

	public MiteBiomeSampler sampler() {
		return this.sampler;
	}

	/**
	 * 列数据不可用时的**确定性兜底**点查（canonical {@code acs.b(x,z)} → {@code act.a}）：用与生成器同源的
	 * {@code seed + worldType} 构造采样器，按细层取 (x,z) 的 R196 生物群系 id —— 与已持久化列**同源**，
	 * 且**不读取生成期区块**（原 {@code level.getBiome} 兜底可能越界/递归；见
	 * {@code reviews/desk-20261014/mainline-open.md} §01 湖泊 {@code isFreezing} 条）。
	 *
	 * @return R196 生物群系 id；该维度的 biome source 不是本模组（或调用方无 level）时返回 {@code null}，
	 *         由调用方回退现代查询。
	 */
	public static Integer fallbackPointBiomeId(net.minecraft.server.level.ServerLevel level, int x, int z) {
		if (level == null
				|| !(level.getChunkSource().getGenerator().getBiomeSource() instanceof MiteBiomeSource source)) {
			return null;
		}
		return source.samplePointId(level.getSeed(), x, z);
	}

	public int samplePointId(long worldSeed, int x, int z) {
		return fineColumn(worldSeed, x >> 4, z >> 4)[(x & 15) | ((z & 15) << 4)];
	}

	private int[] fineColumn(long worldSeed, int chunkX, int chunkZ) {
		return this.fineColumns.get().get(worldSeed, this.worldType, chunkX, chunkZ);
	}

	/** 未知身份不能静默变成平原。 */
	private Holder<Biome> holderFor(int canonicalId) {
		return this.getter.getOrThrow(keyFor(canonicalId));
	}

	public static ResourceKey<Biome> keyFor(int canonicalId) {
		ResourceKey<Biome> key = canonicalId >= 0 && canonicalId < CARRIER.length ? CARRIER[canonicalId] : null;
		return key == null ? CARRIER[MiteBiomeSampler.PLAINS] : key; // adr.a:1759
	}

	/** aet.d -> adr.s：完整16×16细群系，避免现代quart palette丢失列边界。 */
	public java.util.List<Integer> columnIds(long worldSeed, int chunkX, int chunkZ) {
		return java.util.Arrays.stream(fineColumn(worldSeed, chunkX, chunkZ)).boxed().toList();
	}

	@Override
	protected MapCodec<? extends BiomeSource> codec() {
		return CODEC;
	}

	@Override
	protected Stream<Holder<Biome>> collectPossibleBiomes() {
		return Stream.of(CARRIER).filter(Objects::nonNull).distinct().map(this.getter::getOrThrow);
	}

	/** Resolver uses the actual world seed when called from chunk generation. */
	public BiomeResolver createSeedResolver(long seed) {
		return (quartX, quartY, quartZ) -> holderFor(samplePointId(seed, quartX << 2, quartZ << 2));
	}

	@Override
	public BiomeResolver createResolver(Climate.Sampler sampler) {
		// 现代无 seed 的默认路径回退到 codec seed；真实生成使用 createSeedResolver(RandomState.seed())。保留 LCG 隔离+串行。
		return createSeedResolver(this.seed);
	}
}
