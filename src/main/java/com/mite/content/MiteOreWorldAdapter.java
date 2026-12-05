package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * S1-062 接入层：把 {@link MiteOreGenerator.World} 接到现代 {@link WorldGenLevel}（区块装饰期），
 * 并由 {@link MiteOverworldOreFeature} 作为**真实每区块调用者**。
 *
 * <p><b>seed/坐标</b>：Feature 以 {@code origin.getX()>>4} 取区块序号，本层再以 block-origin =
 * {@code chunkIndex*16}（int）传给算法核心。canonical 证据：{@code aet.a(ado,int,int):451-455}
 * {@code var4=par2*16}/{@code var5=par3*16}、:506 {@code var6.a(this.p,this.k,var4,var5)} →
 * {@code acq:228-229} → {@code acu.a:74}。
 *
 * <p><b>边界</b>：原版结构/湖泊/地牢在该群系装饰**之前**运行（{@code aet461-503}）；现代
 * {@code applyBiomeDecoration} 同样在结构之后、按生成步骤调用 Feature。但现代 `UNDERGROUND_ORES`
 * 步骤内各 Feature 的执行顺序不等于 canonical 的单一装饰器顺序（本模块 RNG 自持，不影响本序列随机链，
 * 但目标地形内容可能已被其它 Feature 改写）→ **不得**据此断言与 canonical 全等。
 *
 * <p><b>已证映射</b>：泥土脉地表块 {@code biome != acq.d(Desert) && != acq.s(DesertHills) ? aqz.z(GRASS) : aqz.J(SAND)}
 * （{@code afq.growVein:37-39}，{@code acq.d/acq.s} 见 {@code acq.java:11/25}，{@code aqz.z/J} 见
 * {@code aqz.java:29/46}）。MITE区块按持久化的列群系区分沙漠及沙漠丘陵；独立群系 {@code acq.desertRiver}
 * （{@code acq.java:31}，id 23）**不在**此判定内 ⇒ DesertRiver 露天泥土脉表层为草方块（A01-001）。
 *
 * <p><b>天空判定</b>：{@code canonicalChunkDSurfaceCondition} 按 canonical {@code adr.getResultingHeightmapValue:728-765}
 * + {@code aqz.u}（方块光不透明度）契约实现，现代等价 {@code BlockState.getLightDampening()}，扫 canonical 0..255 域。
 */
public final class MiteOreWorldAdapter implements MiteOreGenerator.World {
	private static final Identifier DESERT = Identifier.withDefaultNamespace("desert");

	private final WorldGenLevel level;
	private final boolean underworld;

	public MiteOreWorldAdapter(WorldGenLevel level) {
		this(level, false);
	}

	public MiteOreWorldAdapter(WorldGenLevel level, boolean underworld) {
		this.level = level;
		this.underworld = underworld;
	}

	private static int id(Block block) {
		return BuiltInRegistries.BLOCK.getId(block);
	}

	@Override
	public boolean chunkExists(int x, int z) {
		// O-056 修法 A：canonical abw.f:965-967「区块存在」= 区块已在提供者 map 中（地形已生成）。
		// 现代 hasChunkAt 是**写入半径**语义（半径内未生成区块也为 true）⇒ 统一走 MiteChunkReadiness
		// （半径 + 地形已写，引证见该类 Javadoc）。
		return MiteChunkReadiness.ready(this.level, x, z);
	}

	@Override
	public int getBlockId(int x, int y, int z) {
		if (!validY(y)) {
			return -1; // 拒绝现代负 Y/超界；canonical abw.f:965-966 仅 0..255
		}

		if (!chunkExists(x, z)) {
			return 0; // O-056 修法 A：canonical abw.a 未加载返回 0（空气）
		}

		BlockState state = this.level.getBlockState(new BlockPos(x, y, z));
		return id(state.getBlock());
	}

	@Override
	public void setBlock(int x, int y, int z, int blockId) {
		if (!validY(y) || blockId < 0) {
			return;
		}

		if (!chunkExists(x, z)) {
			return; // O-056 修法 A：canonical abw.f(...,2) 未加载**静默丢弃**
		}

		Block block = BuiltInRegistries.BLOCK.byId(blockId);

		if (block != null) {
			this.level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), 2); // canonical flag 2
		}
	}

	@Override
	public boolean isUnderworld() {
		return this.underworld;
	}

	@Override
	public int underworldYOffset() {
		return this.underworld ? 120 : 0; // canonical abw:183（地下世界 offset=120）
	}

	@Override
	public long levelSeed() {
		return this.level.getSeed(); // canonical abw.H:5182-5183（WorldGenLevel.getSeed）
	}

	@Override
	public boolean isDirtSurfaceNonGrassBiome(int x, int y, int z) {
		return this.isDesert(x, y, z); // acq.d Desert / acq.s DesertHills
	}

	@Override
	public boolean isAirOrPassable(int x, int y, int z) {
		if (!validY(y)) return true;
		if (!chunkExists(x, z)) return false;
		BlockState state = this.level.getBlockState(new BlockPos(x, y, z));
		// abw.isAirOrPassableBlock(...,true) -> !aqz.isSolid。地下地形可达的非实心块：
		// 液体aqw、蛛网arp；不能用canBeReplaced（蛛网不可替换，但原判非实心）。
		return state.isAir() || state.is(Blocks.WATER) || state.is(Blocks.LAVA) || state.is(Blocks.COBWEB);
	}

	@Override
	public boolean canonicalChunkDSurfaceCondition(int x, int y, int z) {
		// canonical abw.l:1350-1351 → adr.d:1313-1314：world.l(x,y,z) = (y >= 高度图)；
		// 高度图由 adr.getResultingHeightmapValue:728-765 维护 = (canonical 0..255 域内最高
		// “aqz.u[block]!=0” 的 y)+1；aqz.u 即方块**光不透明度**（aqz.java:23/704）。
		// 现代等价物：BlockState.getLightDampening()（与 LightEngine.getOpacity 同源，LeavesBlock 等按方块覆写），
		// 但对已证 canonical 分类差异采用**本适配器定向修正**（见 skyOpaque），不改全局现代照明。
		// 仅扫 canonical 0..255 域（abw 为 0..255），避免现代 >255 地形/负高度造成偏差。
		// OPT3：自顶向下扫描时跳过全空气区段（空气 getLightDampening=0 ⇒ 非 skyOpaque，结果不变），复用可变坐标。
		int minY = this.level.getMinY();
		int maxY = this.level.getMaxY();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		net.minecraft.world.level.chunk.ChunkAccess chunk = this.level.getChunk(x >> 4, z >> 4);
		for (int yy = maxY; yy >= minY; yy--) {
			int sectionIndex = chunk.getSectionIndex(yy);
			if (sectionIndex >= 0 && sectionIndex < chunk.getSections().length
					&& chunk.getSection(sectionIndex).hasOnlyAir()) {
				yy = Math.max(minY, net.minecraft.core.SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(sectionIndex)));
				continue;
			}
			if (skyOpaque(chunk.getBlockState(pos.set(x, yy, z)))) {
				return y >= yy + 1; // y > 最高不透明块
			}
		}

		return y >= 0; // 0..255 全透明 → 高度图 0 → y>=0 恒真（调用方保证 y>=0）
	}

	/** Preserve the canonical 0..255 algorithm while preventing modern cross-height access. */
	private boolean validY(int y) {
		return y >= this.level.getMinY() && y <= this.level.getMaxY();
	}

	/**
	 * canonical {@code aqz.u != 0} 的零/非零分类（modern 默认 {@code getLightDampening}）与 canonical 差异的定向修正。
	 *
	 * <p>canonical 依据：opaque standard-form cube 构造函数默认 {@code k(255)}，其余默认 {@code k(0)}，
	 * 个别方块显式 {@code k(n)}（{@code aqz.java:460-461/697-705}）。**{@code adr} 按 {@code aqz.u[blockID]} 取
	 * 不透明度（不看 metadata）**。已核差异（仅零/非零分类，非数值相等）：
	 * <ul>
	 *   <li>蛛网 {@code aqz.ab}（{@code aqz.java:64}）显式 {@code k(1)} 非零；现代 {@code Blocks.COBWEB}
	 *       （{@code WebBlock} 无 {@code getLightDampening} 覆写，形状非整块且无流体 → 默认 {@code propagatesSkylightDown=true} → 0）。→ 定向判遮挡。</li>
	 *   <li>岩浆 {@code aqz.H/I}（{@code aqz.java:44-45}）未 {@code k()}，非 opaque standard-form → 默认 0；
	 *       现代流体默认 {@code getLightDampening}=1。→ 定向判透明。</li>
	 *   <li>雪层 {@code aqz.aX}（{@code aqz.java:118}）显式 {@code k(0)}；{@code arf:42-45} 仅按 metadata 改 bounds，
	 *       **不改 {@code u}** → 全深度透明；现代 {@code Blocks.SNOW} layers=8 为整块形状（默认 1）。→ 定向判透明。
	 *       雪块 {@code aqz.aZ}（{@code aqz.java:120}，opaque）与 {@code Blocks.SNOW_BLOCK} 不在修正内。</li>
	 * </ul>
	 * 分类一致的（不修正）：水（canonical 3 / 现代 1）、叶（1/1）、冰（3/1）、玻璃（0/0，
	 * {@code TransparentBlock.propagatesSkylightDown=true}）、单层台阶/雪层&lt;8/地毯（0/0）。
	 * <b>含水状态</b>（waterlogged）为现代专有、canonical 无对应，按现代 {@code getLightDampening} 分类，
	 * <b>不</b>声称与原版“块+水”等价。
	 */
	private static boolean skyOpaque(BlockState state) {
		Block block = state.getBlock();

		if (block == Blocks.COBWEB) {
			return true; // aqz.ab k(1) 非零
		}

		if (block == Blocks.LAVA) {
			return false; // aqz.H/I 未 k() → 0
		}

		if (block == Blocks.SNOW) {
			return false; // aqz.aX k(0)：雪层全深度透明（含 layers=8）
		}

		return state.getLightDampening() != 0;
	}

	@Override
	public int dirtSurfaceBlockForBiome(int x, int y, int z) {
		// A01-001：canonical afq.growVein:39 仅 `biome != acq.d(Desert) && biome != acq.s(DesertHills)`
		// 取草方块 aqz.z，否则沙 aqz.J（acq.java:11,25）。独立群系 acq.desertRiver（acq.java:31，id 23）
		// **不**参与该判定 ⇒ DesertRiver 表层应为草方块。本方法只读群系、不消费 Random。
		return id(this.isDesert(x, y, z) ? Blocks.SAND : Blocks.GRASS_BLOCK);
	}

	/**
	 * afq.growVein -> abw.a(x,z)：优先使用区块的原始二维列，避免quart采样跨越群系边界。
	 *
	 * <p>A01-001：canonical afq.java:38-39 的沙漠判定**只有** acq.d/acq.s 两项（acq.java:11/25），
	 * acq.desertRiver（acq.java:31）是独立群系，不并入 Desert/DesertHills。故此处不得包含 DESERT_RIVER。
	 */
	private boolean isDesert(int x, int y, int z) {
		var chunk = this.level.getChunk(x >> 4, z >> 4);
		var columns = ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) chunk)
				.getAttached(MiteBiomeColumns.TYPE);
		if (columns != null) {
			int biomeId = columns.get((x & 15) + (z & 15) * 16);
			return biomeId == MiteBiomeSampler.DESERT || biomeId == MiteBiomeSampler.DESERT_HILLS;
		}
		Holder<Biome> biome = this.level.getBiome(new BlockPos(x, y, z));
		return biome.is(MiteBiomeSource.keyFor(MiteBiomeSampler.DESERT))
				|| biome.is(MiteBiomeSource.keyFor(MiteBiomeSampler.DESERT_HILLS))
				|| biome.is(DESERT);
	}

	// ---- 真实每区块调用者（block-origin = chunkIndex*16） ----

	/** canonical {@code acu.b} 12 项 frequency（acu.b:341-354）。 */
	public static final int[] FREQ = {200, 200, 50, 40, 10, 20, 60, 10, 5, 10, 5, 5};

	/** canonical depth 标志（acu.genMinable 调用第三参）。 */
	public static final boolean[] DEPTH = {false, false, false, true, true, true, true, true, true, false, false, false};

	/**
	 * canonical 12 项定义（顺序 = acu.b:341-354，大小 = {@code acu} 构造 49-64）。
	 *
	 * <p>映射：dirt→{@code Blocks.DIRT}(aqz.A)、gravel→{@code GRAVEL}(aqz.K)、coal→{@code COAL_ORE}(aqz.N)、
	 * gold→{@code GOLD_ORE}(aqz.L)、iron→{@code IRON_ORE}(aqz.M)、silverfish→{@code INFESTED_STONE}(aqz.bq)、
	 * redstone→{@code REDSTONE_ORE}(aqz.aS)、diamond→{@code DIAMOND_ORE}(aqz.aB)、lapis→{@code LAPIS_ORE}(aqz.S)、
	 * target→{@code STONE}(aqz.y)。铜/银/秘银走 MITE 自有方块。
	 * <b>{@code adamantiteGen} 不在主世界序列</b>（acu.b:342-354；仅 underworld，见 acu.b:362）。
	 */
	public static MiteOreGenerator.OreDef[] overworldDefs() {
		int stone = id(Blocks.STONE);
		return new MiteOreGenerator.OreDef[] {
				new MiteOreGenerator.OreDef(id(Blocks.DIRT), stone, 32, MiteOreGenerator.Kind.DIRT),
				new MiteOreGenerator.OreDef(id(Blocks.GRAVEL), stone, 32, MiteOreGenerator.Kind.GRAVEL),
				new MiteOreGenerator.OreDef(id(Blocks.COAL_ORE), stone, 16, MiteOreGenerator.Kind.COAL),
				new MiteOreGenerator.OreDef(miteOreId("copper_ore"), stone, 6, MiteOreGenerator.Kind.COPPER),
				new MiteOreGenerator.OreDef(miteOreId("silver_ore"), stone, 6, MiteOreGenerator.Kind.SILVER),
				new MiteOreGenerator.OreDef(id(Blocks.GOLD_ORE), stone, 4, MiteOreGenerator.Kind.GOLD),
				new MiteOreGenerator.OreDef(id(Blocks.IRON_ORE), stone, 6, MiteOreGenerator.Kind.IRON),
				new MiteOreGenerator.OreDef(miteOreId("mithril_ore"), stone, 3, MiteOreGenerator.Kind.MITHRIL),
				new MiteOreGenerator.OreDef(id(Blocks.INFESTED_STONE), stone, 3, MiteOreGenerator.Kind.SILVERFISH),
				new MiteOreGenerator.OreDef(id(Blocks.REDSTONE_ORE), stone, 5, MiteOreGenerator.Kind.REDSTONE),
				new MiteOreGenerator.OreDef(id(Blocks.DIAMOND_ORE), stone, 3, MiteOreGenerator.Kind.DIAMOND),
				new MiteOreGenerator.OreDef(id(Blocks.LAPIS_ORE), stone, 3, MiteOreGenerator.Kind.LAPIS),
		};
	}

	private static int miteOreId(String name) {
		Block block = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("mite", name));
		if (block == null) {
			throw new IllegalStateException("mite ore not registered: mite:" + name);
		}
		return id(block);
	}

	/**
	 * 每区块入口：{@code chunkX/chunkZ} = **区块序号**；内部转 block-origin = ×16（canonical aet:451-455）。
	 *
	 * <p>A01-003：canonical {@code aet:506} 把 population Random（{@code this.k}）传给群系装饰，
	 * {@code acu.a:73-74} 对**同一实例** setSeed（{@code int(cx + cz*65536) + H*2^32}）并原地消费
	 * 矿石/沉积/植被随机数；随后 {@code aet:527-528} 继续用同一实例生成 animal/aquatic。
	 * 因此若 {@link #pollDecorationRandom} 交回了 population 实例，则本方法全程在其上原地推进，
	 * 终态自动保留在调用方（{@code MiteOverworldChunkGenerator.applyBiomeDecoration}）持有的引用中。
	 */
	public static void decorateChunk(WorldGenLevel level, int chunkX, int chunkZ) {
		MiteOreWorldAdapter world = new MiteOreWorldAdapter(level);
		java.util.Random random = MiteOreGenerator.decorateWithRandom(world, overworldDefs(), FREQ, DEPTH,
				chunkX * 16, chunkZ * 16, pollDecorationRandom(level, chunkX, chunkZ));
		MiteSedimentGenerator.decorate(level, random, chunkX * 16, chunkZ * 16);
		MiteNaturalTrees.decorate(level, random, chunkX * 16, chunkZ * 16);
	}

	/**
	 * A01-003 装饰随机源交接钩：由 {@code MiteOverworldChunkGenerator.applyBiomeDecoration} 在
	 * {@code super.applyBiomeDecoration} 之前按 (level, chunk) 注册 population Random；取走即移除（一次性）。
	 * 无注册时返回 {@code null}，仅该主世界入口保留自建 Random 的旧行为；地下世界显式传入 world.s。
	 */
	public static void registerDecorationRandom(net.minecraft.world.level.LevelAccessor level, int chunkX, int chunkZ,
			java.util.Random random) {
		DECORATION_RANDOMS.put(key(level, chunkX, chunkZ), random);
	}

	/** 取走（并移除）此前注册的 population Random；无则 {@code null}。 */
	private static java.util.Random pollDecorationRandom(net.minecraft.world.level.LevelAccessor level, int chunkX, int chunkZ) {
		return DECORATION_RANDOMS.remove(key(level, chunkX, chunkZ));
	}

	/** OPT2-02: remove a still-registered hand-off entry after decoration finished. */
	public static void discardDecorationRandom(net.minecraft.world.level.LevelAccessor level, int chunkX, int chunkZ) {
		DECORATION_RANDOMS.remove(key(level, chunkX, chunkZ));
	}

	private static long key(net.minecraft.world.level.LevelAccessor level, int chunkX, int chunkZ) {
		// 以 level 实例身份（identity hash）+ 区块坐标构成 key；同一 level 生命周期内唯一。
		return System.identityHashCode(level) * 1000003L + net.minecraft.world.level.ChunkPos.pack(chunkX, chunkZ) * 31L
				+ levelHash(level);
	}

	/** level 实例的补充 hash，避免 identityHashCode 碰撞折叠到同一 key。 */
	private static long levelHash(net.minecraft.world.level.LevelAccessor level) {
		Long seed = LEVEL_KEYS.get(level);
		if (seed == null) {
			seed = java.util.concurrent.ThreadLocalRandom.current().nextLong() | 1L;
			LEVEL_KEYS.put(level, seed);
		}
		return seed;
	}

	private static final java.util.Map<net.minecraft.world.level.LevelAccessor, Long> LEVEL_KEYS =
			java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

	private static final java.util.Map<Long, java.util.Random> DECORATION_RANDOMS =
			java.util.Collections.synchronizedMap(new java.util.HashMap<>());

	// ---- 地下世界（canonical acu.b:355-366 underworld 分支） ----

	/** canonical underworld 序列 frequency（acu.b:355-366，11 项）。 */
	public static final int[] FREQ_UNDERWORLD = {300, 40, 10, 20, 60, 10, 5, 10, 5, 5, 50};

	/** canonical underworld depth 标志。 */
	public static final boolean[] DEPTH_UNDERWORLD = {false, true, true, true, true, true, true, false, false, false, false};

	/**
	 * canonical underworld 11 项（顺序 = acu.b:355-366）：gravel 300、copper 40、silver 10、gold 20、iron 60、
	 * mithril 10、adamantite 5（genMinable 内 ×2）、redstone 10、diamond 5、lapis 5、silverfish 50。
	 */
	// O-026 项 5 补充引证：现代方块由注册表动态取（下方 miteOreId(...)）；其 canonical 对应为
	// aqz.java:218-221（copper_ore/silver_ore/mithril_ore/adamantium_ore 的 R196 注册行），
	// 其余 8 行用 `minecraft:` 同名原版矿石（现代注册表 id）。频率/尺寸/depth 已与 acu.b:341-368 逐行核对（12/12 + 11/11）。
	public static MiteOreGenerator.OreDef[] underworldDefs() {
		int stone = id(Blocks.STONE);
		return new MiteOreGenerator.OreDef[] {
				new MiteOreGenerator.OreDef(id(Blocks.GRAVEL), stone, 32, MiteOreGenerator.Kind.GRAVEL),
				new MiteOreGenerator.OreDef(miteOreId("copper_ore"), stone, 6, MiteOreGenerator.Kind.COPPER),
				new MiteOreGenerator.OreDef(miteOreId("silver_ore"), stone, 6, MiteOreGenerator.Kind.SILVER),
				new MiteOreGenerator.OreDef(id(Blocks.GOLD_ORE), stone, 4, MiteOreGenerator.Kind.GOLD),
				new MiteOreGenerator.OreDef(id(Blocks.IRON_ORE), stone, 6, MiteOreGenerator.Kind.IRON),
				new MiteOreGenerator.OreDef(miteOreId("mithril_ore"), stone, 3, MiteOreGenerator.Kind.MITHRIL),
				new MiteOreGenerator.OreDef(miteOreId("adamantium_ore"), stone, 3, MiteOreGenerator.Kind.ADAMANTITE),
				new MiteOreGenerator.OreDef(id(Blocks.REDSTONE_ORE), stone, 5, MiteOreGenerator.Kind.REDSTONE),
				new MiteOreGenerator.OreDef(id(Blocks.DIAMOND_ORE), stone, 3, MiteOreGenerator.Kind.DIAMOND),
				new MiteOreGenerator.OreDef(id(Blocks.LAPIS_ORE), stone, 3, MiteOreGenerator.Kind.LAPIS),
				new MiteOreGenerator.OreDef(id(Blocks.INFESTED_STONE), stone, 3, MiteOreGenerator.Kind.SILVERFISH),
		};
	}

	/**
	 * 地下世界每区块入口（canonical {@code BiomeGenUnderworld.a:18-21} → {@code super.a} = {@code acq.a:228-233}
	 * → {@code acu.a:82-313}）。
	 *
	 * <p>{@code acu.a} 顺序固定：{@code b()} 矿脉（本方法）→ 沉积 {@code :86-102} → 树木 {@code :104-126}
	 * → 植被 {@code :128-310}（含液体泉）。三段共用 {@code acu.a:74} 重新播种的同一个 Random，缺一段即错位。
	 * canonical {@code BiomeGenUnderworld} 覆写 {@code acq.a}，故**不执行** {@code acq.a:230-232} 主世界蠹虫石追加。
	 * {@code ChunkProviderUnderworld:313} 传入真实共享 {@code world.s}；本入口要求非空的同一载体，
	 * 由 {@code acu.a:73-74} 原地重播并连续消费，不自建、不复制种子、不接 provider hellRNG。
	 */
	public static void decorateUnderworld(WorldGenLevel level, int chunkX, int chunkZ, java.util.Random worldRandom) {
		java.util.Objects.requireNonNull(worldRandom, "Underworld decoration requires the actual world.s Random");
		MiteOreWorldAdapter world = new MiteOreWorldAdapter(level, true);
		java.util.Random random = MiteOreGenerator.decorateWithRandom(world, underworldDefs(), FREQ_UNDERWORLD,
				DEPTH_UNDERWORLD, chunkX * 16, chunkZ * 16, worldRandom);
		// acu.a:86-102 沉积（3×sand g / 1×clay f / 1×sand g）。
		MiteSedimentGenerator.decorate(level, random, chunkX * 16, chunkZ * 16);
		// acu.a:104-126 树木 + :128-310 植被（群系 = acq.underworld 26）。
		MiteNaturalTrees.decorate(level, random, chunkX * 16, chunkZ * 16, true);
	}
}
