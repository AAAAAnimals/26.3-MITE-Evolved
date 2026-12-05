package com.mite.content;

import java.util.HashMap;
import java.util.Map;

/**
 * S1-066 主世界生成上下文（canonical 组合）：真实粗细群系采样 → 基础地形/地表 → aeq 洞穴 → aem 峡谷 →
 * （{@code earliest>=139}）洞穴网络 → 蛛网。输出为**结构前数组** + **保留的 pending**（不在本阶段落砂）。
 *
 * <p>生命周期（生产事实口径，勿按旧版「任务独占」理解）：世界 seed/worldType/earliest 为不可变输入，本上下文
 * **每生成器实例一份**——canonical 洞穴网络是区块提供者的实例字段、每世界一份（{@code aet.java:25}），外部查询经
 * chunk provider 取同一份（{@code js.java:1802-1814}）。生产入口 {@code MiteOverworldChunkGenerator} 在
 * {@code generationLock} 内**串行**惰性创建本上下文（{@code MiteOverworldChunkGenerator.java:164-175}，可重入锁覆盖
 * 地形/高度/基座/装饰四个入口），并拒绝改绑其它 worldSeed/release；因此 Sampler 的层链 LCG、Surface 缓冲、网络缓存
 * 虽为可变状态，实际访问全部串行。
 *
 * <p>并发性质（写清以免被误改成「每任务一份」）：洞穴网络 stub 是 {@code (seed, origin)} 的纯函数（入口每次
 * {@code setSeed(worldSeed)} → {@code setSeed(chunkSeed)} 之后才抽随机量），两份 memo HashMap 仅作备忘、
 * {@code this.stub} 只在 true 返回后立刻被读 ⇒ **多实例不会改变方块产出，只有并发交错会**；canonical 1.6.4 的
 * 单线程语义即由上述可重入锁等价实现（多此一份实例反而会破坏「每世界单份」语义）。不注册现代生成器、不加载游戏、
 * 不挂空结构回调。蛛网 RNG 表由显式 seed 初始化（不静默改变 canonical 全局首次初始化语义）。
 */
public final class MiteOverworldGenerationContext {
	private final long seed;
	private final MiteBiomeSampler.WorldType worldType;
	private final int earliest;

	private final MiteBiomeSampler sampler;
	private final MiteSurfaceGenerator surface;
	private final MiteCobwebPlacer cobweb;
	private final MiteCaveNetworkMapGen network;
	private final Map<Integer, Integer> pending = new HashMap<>();
	private final HashMap<Long, int[]> fineCache = new HashMap<>();

	/**
	 * @param cobweb 显式注入的、已初始化蛛网表来源（canonical RNG 全局首次初始化由会话级所有者后续桥接；
	 *               本上下文不静默以 worldSeed 绑定，也不建立/重置全局生命周期）
	 */
	/**
	 * 纯算法构造器（**probe-only / 显式已知版本**）：直接接收 earliest int。生产入口请用
	 * {@link #fromRelease(long, MiteBiomeSampler.WorldType, MiteReleaseData, MiteCobwebPlacer)}（强制 requireKnown，unknown 抛出）。
	 */
	public MiteOverworldGenerationContext(long seed, MiteBiomeSampler.WorldType worldType, int earliest, MiteCobwebPlacer cobweb) {
		this.seed = seed;
		this.worldType = worldType;
		this.earliest = earliest;
		this.sampler = new MiteBiomeSampler(seed, worldType);
		this.surface = new MiteSurfaceGenerator(seed);
		this.cobweb = cobweb;
		this.network = new MiteCaveNetworkMapGen(this.netWorld());
	}

	/**
	 * **生产入口**：受控版本可信值 → 生成上下文。只经 {@link MiteReleaseData#requireKnown()} 取 earliest（**unknown 抛出且不生成**）；
	 * 原值传入既有地形→地表→洞穴→峡谷→网络→蛛网组合，不改变随机顺序/缓存生命周期/pending 所有权。
	 * 不提供可静默传入 196 的普通生产重载。
	 */
	public static MiteOverworldGenerationContext fromRelease(long seed, MiteBiomeSampler.WorldType worldType, MiteReleaseData release, MiteCobwebPlacer cobweb) {
		int earliest = release.requireKnown();
		return new MiteOverworldGenerationContext(seed, worldType, earliest, cobweb);
	}

	public int earliestRelease() {
		return this.earliest;
	}

	/** Canonical js:1802-1814: query the terrain generator's existing network under its generation lock. */
	public MiteCaveNetworkStub getCaveNetworkStubAt(int chunkX, int chunkZ) {
		return this.network.getCaveNetworkStubAt(chunkX, chunkZ);
	}

	/**
	 * canonical {@code abw:6079} + {@code 428} + {@code ls.a(double):18-19}：int 先转 float，三项 float 乘加后转 double，
	 * 再 {@code (float)Math.sqrt} 后扩大为 double（精度不可省）。供网络距离门与验收逐 double 位核对。
	 */
	public static double distanceFromWorldOrigin(int blockX, int blockZ) {
		float fx = blockX;
		float fz = blockZ;
		double sq = fx * fx + 0.0F * 0.0F + fz * fz;
		return (float) Math.sqrt(sq);
	}

	/** canonical acs/act：按区块缓存细 16×16 群系（点查与细列同源，调用次序不变）。 */
	private int[] fineForChunk(int cx, int cz) {
		long key = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
		int[] a = this.fineCache.get(key);
		if (a == null) {
			a = this.sampler.getFineIds(cx * 16, cz * 16, 16, 16);
			this.fineCache.put(key, a);
		}
		return a;
	}

	private int pointId(int x, int z) {
		int[] a = this.fineForChunk(x >> 4, z >> 4);
		return a[(x & 15) + (z & 15) * 16];
	}

	/**
	 * 生成“结构前数组”（canonical aet:285-294）：地形+地表 → aeq → aem → network(>=139) → 蛛网。
	 * 返回 pending（xz_index→y），供结构后（earliest>=189）阶段消费；本方法不落砂。
	 */
	/**
	 * 仅基础地形+地表（真实采样→地形参考差分用；不含洞穴/峡谷/网络/蛛网）。
	 */
	public void generateTerrainSurfaceChunk(int cx, int cz, byte[] blocks) {
		int[] coarseIds = this.sampler.getCoarseIds(cx * 4 - 2, cz * 4 - 2, 10, 10);
		float[] coarseD = new float[100];
		float[] coarseE = new float[100];
		for (int i = 0; i < 100; i++) {
			MiteBiomeCatalog.Entry e = MiteBiomeCatalog.get(coarseIds[i]);
			coarseD[i] = e.depth;
			coarseE[i] = e.scale;
		}
		int[] fineIds = this.fineForChunk(cx, cz);
		byte[] top = new byte[256];
		byte[] filler = new byte[256];
		float[] temp = new float[256];
		for (int i = 0; i < 256; i++) {
			MiteBiomeCatalog.Entry e = MiteBiomeCatalog.get(fineIds[i]);
			top[i] = e.top;
			filler[i] = e.filler;
			temp[i] = e.temperature;
		}
		this.surface.generateChunk(cx, cz, blocks, coarseD, coarseE, top, filler, temp, this.earliest);
	}

	/**
	 * 生成“结构前数组”（canonical aet:285-294）：地形+地表 → aeq → aem → network(>=139) → 蛛网。
	 * 返回 pending（xz_index→y），供结构后（earliest>=189）阶段消费；本方法不落砂。
	 */
	public Map<Integer, Integer> generateStructurePreChunk(int cx, int cz, byte[] blocks) {
		int[] coarseIds = this.sampler.getCoarseIds(cx * 4 - 2, cz * 4 - 2, 10, 10);
		float[] coarseD = new float[100];
		float[] coarseE = new float[100];
		for (int i = 0; i < 100; i++) {
			MiteBiomeCatalog.Entry e = MiteBiomeCatalog.get(coarseIds[i]);
			coarseD[i] = e.depth;
			coarseE[i] = e.scale;
		}

		// 2) 细 16×16 top/filler/temp（canonical aet:286 起点 (cx*16, cz*16)）
		int[] fineIds = this.fineForChunk(cx, cz);
		byte[] top = new byte[256];
		byte[] filler = new byte[256];
		float[] temp = new float[256];
		for (int i = 0; i < 256; i++) {
			MiteBiomeCatalog.Entry e = MiteBiomeCatalog.get(fineIds[i]);
			top[i] = e.top;
			filler[i] = e.filler;
			temp[i] = e.temperature;
		}

		// 3) 基础地形 + 地表（区块播种一次，Random 继续）
		this.surface.generateChunk(cx, cz, blocks, coarseD, coarseE, top, filler, temp, this.earliest);

		// 4) aeq 洞穴（pending 收集到本上下文，不在此落砂）
		this.pending.clear();
		new MiteCaveGenerator(this.caveWorld()).generate(cx, cz, blocks);

		// 5) aem 峡谷
		new MiteRavineGenerator(this.ravineWorld()).generate(cx, cz, blocks);

		// 6) 洞穴网络（earliest>=139）
		if (this.earliest >= 139) {
			this.network.generate(cx, cz, blocks);
		}

		// 7) 蛛网（共享地表后 Random）
		this.cobweb.placeRandomCobwebs(blocks, this.surface.getRandom());

		// 返回独立快照（不改变原 put 覆盖语义）；下一次生成不会清空此前返回结果
		return new HashMap<>(this.pending);
	}

	// ===== World 适配（点查/频率/top/距离原方法） =====
	private MiteCaveGenerator.World caveWorld() {
		return new MiteCaveGenerator.World() {
			@Override
			public long levelSeed() {
				return MiteOverworldGenerationContext.this.seed;
			}

			@Override
			public MiteCaveGenerator.BiomeCat biomeCategory(int blockX, int blockZ) {
				return MiteBiomeCatalog.caveCategory(MiteOverworldGenerationContext.this.pointId(blockX, blockZ));
			}

			@Override
			public int biomeTopBlockId(int blockX, int blockZ) {
				return MiteBiomeCatalog.get(MiteOverworldGenerationContext.this.pointId(blockX, blockZ)).top;
			}

			@Override
			public int earliestRelease() {
				return MiteOverworldGenerationContext.this.earliest;
			}

			@Override
			public void addPendingSandFall(int xzIndex, int y) {
				MiteOverworldGenerationContext.this.pending.put(xzIndex, y);
			}
		};
	}

	private MiteRavineGenerator.World ravineWorld() {
		return new MiteRavineGenerator.World() {
			@Override
			public long levelSeed() {
				return MiteOverworldGenerationContext.this.seed;
			}

			@Override
			public boolean isGenerationAllowed(int blockX, int blockZ) {
				return !MiteBiomeCatalog.isOcean(MiteOverworldGenerationContext.this.pointId(blockX, blockZ));
			}

			@Override
			public int biomeTopBlockId(int blockX, int blockZ) {
				return MiteBiomeCatalog.get(MiteOverworldGenerationContext.this.pointId(blockX, blockZ)).top;
			}

			@Override
			public int earliestRelease() {
				return MiteOverworldGenerationContext.this.earliest;
			}
		};
	}

	private MiteCaveNetworkMapGen.World netWorld() {
		return new MiteCaveNetworkMapGen.World() {
			@Override
			public long levelSeed() {
				return MiteOverworldGenerationContext.this.seed;
			}

			@Override
			public boolean isGenerationAllowed(int blockX, int blockZ) {
				return !MiteBiomeCatalog.isOcean(MiteOverworldGenerationContext.this.pointId(blockX, blockZ));
			}

			@Override
			public double getDistanceFromWorldOrigin(int blockX, int blockZ) {
				return MiteOverworldGenerationContext.distanceFromWorldOrigin(blockX, blockZ);
			}
		};
	}
}
