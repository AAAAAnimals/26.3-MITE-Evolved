package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * S1-063 接入层：把 {@link MiteLakeGenerator.World} 接到现代 {@link WorldGenLevel}（区块装饰期）。
 *
 * <p><b>canonical 数字 id ↔ 现代方块</b>见 {@link #toCanonical}/{@link #toModern}。仅湖体用到的身份映射，
 * 其它返回 {@code -1}（非 air、不匹配任何 canonical 比较）。
 *
 * <p><b>已知适配/前置（如实，不冒称等价）</b>：①材质委托 {@code MiteMaterialContract} 原版分类；
 * ②{@code isLegalOn} 对已映射自然方块使用显式液体/null 支撑，未映射方块仍用现代 {@code BlockState.canSurvive} 近似；
 * ③天光 {@code getSkylight} 用 {@code WorldGenLevel.getBrightness(SKY)}（装饰期可能未计算/为 0）；
 * ④二维群系优先读持久化原版列，无列的旧/现代区块仍用现代 3D 群系近似；⑤{@code getHeight} = canonical
 * {@code abw.f(x,z):1418-1429}（高度图 {@code aqz.u[id] > 0}，纵向域 {@code 0..255}，域外/未就绪区块 0）。
 */
public final class MiteLakeWorldAdapter implements MiteLakeGenerator.World {
	private final WorldGenLevel level;

	public MiteLakeWorldAdapter(WorldGenLevel level) {
		this.level = level;
	}

	// ---- canonical id 映射 ----

	static int toCanonical(BlockState state) {
		if (state.isAir()) {
			return MiteLakeGenerator.AIR;
		}

		Block b = state.getBlock();

		if (b == Blocks.WATER) {
			return MiteLakeGenerator.WATER;
		}

		if (b == Blocks.LAVA) {
			return MiteLakeGenerator.LAVA;
		}

		if (b == Blocks.GRASS_BLOCK) {
			return MiteLakeGenerator.GRASS;
		}

		if (b == Blocks.DIRT || b == Blocks.COARSE_DIRT || b == Blocks.ROOTED_DIRT) {
			return MiteLakeGenerator.DIRT;
		}

		if (b == Blocks.STONE || b == Blocks.DEEPSLATE) {
			return MiteLakeGenerator.STONE;
		}

		if (b == Blocks.SNOW) {
			return MiteLakeGenerator.SNOW;
		}

		if (b == Blocks.ICE || b == Blocks.PACKED_ICE || b == Blocks.BLUE_ICE) {
			return MiteLakeGenerator.ICE;
		}

		if (b == Blocks.MYCELIUM) {
			return MiteLakeGenerator.MYCELIUM;
		}

		if (logSpecies(b) >= 0) {
			return MiteLakeGenerator.LOG; // 仅 canonical 四树种原木；现代额外 LOGS 成员返回 -1（不识别、不静默改橡木）；不参与补齐，原状态保护未保证
		}

		if (state.is(BlockTags.LEAVES)) {
			return MiteLakeGenerator.LEAVES;
		}

		if (state.is(BlockTags.PLANKS)) {
			return MiteLakeGenerator.PLANKS;
		}

		return -1;
	}

	private static BlockState toModern(int blockId, int meta) {
		return switch (blockId) {
			case MiteLakeGenerator.AIR -> Blocks.AIR.defaultBlockState();
			case MiteLakeGenerator.STONE -> Blocks.STONE.defaultBlockState();
			case MiteLakeGenerator.GRASS -> Blocks.GRASS_BLOCK.defaultBlockState();
			case MiteLakeGenerator.DIRT -> Blocks.DIRT.defaultBlockState();
			case MiteLakeGenerator.PLANKS -> Blocks.OAK_PLANKS.defaultBlockState();
			case MiteLakeGenerator.WATER -> Blocks.WATER.defaultBlockState();
			case MiteLakeGenerator.LAVA -> Blocks.LAVA.defaultBlockState();
			case MiteLakeGenerator.LOG -> logBlockForSpecies(meta & 3).defaultBlockState()
					.setValue(RotatedPillarBlock.AXIS, logAxis(meta));
			case MiteLakeGenerator.LEAVES -> Blocks.OAK_LEAVES.defaultBlockState();
			case MiteLakeGenerator.SNOW -> Blocks.SNOW.defaultBlockState();
			case MiteLakeGenerator.ICE -> Blocks.ICE.defaultBlockState();
			case MiteLakeGenerator.MYCELIUM -> Blocks.MYCELIUM.defaultBlockState();
			default -> Blocks.AIR.defaultBlockState();
		};
	}

	/** MITE 原木 metadata 轴向（对齐 arj：bit 4=WE→X，bit 8=NS→Z，否则 Y）。 */
	private static Direction.Axis logAxis(int meta) {
		return switch (meta & 12) {
			case 4 -> Direction.Axis.X;
			case 8 -> Direction.Axis.Z;
			default -> Direction.Axis.Y;
		};
	}

	/** canonical {@code arj:2/43-44/58-59}：低两位树种（0 oak / 1 spruce / 2 birch / 3 jungle）；现代额外原木返回 -1。 */
	private static int logSpecies(Block block) {
		if (block == Blocks.OAK_LOG) {
			return 0;
		}

		if (block == Blocks.SPRUCE_LOG) {
			return 1;
		}

		if (block == Blocks.BIRCH_LOG) {
			return 2;
		}

		if (block == Blocks.JUNGLE_LOG) {
			return 3;
		}

		return -1;
	}

	private static Block logBlockForSpecies(int species) {
		return switch (species & 3) {
			case 1 -> Blocks.SPRUCE_LOG;
			case 2 -> Blocks.BIRCH_LOG;
			case 3 -> Blocks.JUNGLE_LOG;
			default -> Blocks.OAK_LOG;
		};
	}

	// ---- World ----

	@Override
	public int getBlockId(int x, int y, int z) {
		if (!validY(y)) {
			return MiteLakeGenerator.AIR;
		}

		if (!MiteChunkReadiness.ready(this.level, x, z)) {
			return MiteLakeGenerator.AIR; // O-056 修法 A：canonical abw.a 未加载返回 0（空气）
		}

		return toCanonical(this.level.getBlockState(new BlockPos(x, y, z)));
	}

	@Override
	public int getMetadata(int x, int y, int z) {
		// canonical afm:206-215 复制上格原木 metadata：低两位树种（arj:43-44）+ 轴向位（4=WE/X，8=NS/Z，0=Y）。
		if (!MiteChunkReadiness.ready(this.level, x, z)) {
			return 0; // O-056 修法 A：canonical abw.h 未加载返回 0
		}

		BlockState state = this.level.getBlockState(new BlockPos(x, y, z));
		int species = logSpecies(state.getBlock());

		if (species < 0) {
			return 0;
		}

		Direction.Axis axis = state.getValue(RotatedPillarBlock.AXIS);
		int axisBits = axis == Direction.Axis.X ? 4 : axis == Direction.Axis.Z ? 8 : 0;
		return species | axisBits;
	}

	@Override
	public void setBlock(int x, int y, int z, int blockId, int meta) {
		if (!validY(y)) {
			return;
		}

		if (!MiteChunkReadiness.ready(this.level, x, z)) {
			return; // O-056 修法 A：canonical abw.f(...,2) 未加载**静默丢弃**
		}

		BlockPos pos = new BlockPos(x, y, z);
		BlockState state = toModern(blockId, meta);
		this.level.setBlock(pos, state, 2);
		MiteFluidTicks.mark(this.level, pos, state); // 湖体水/岩浆需标记后才会流动
	}

	@Override
	public boolean isAir(int x, int y, int z) {
		// canonical abw.c(x,y,z) = 方块 id 为 0；未加载区块读 id=0 ⇒ 判为空气（O-056 修法 A）
		if (!MiteChunkReadiness.ready(this.level, x, z)) {
			return true;
		}

		return this.level.getBlockState(new BlockPos(x, y, z)).isAir();
	}

	/** canonical 材质映射：委托无游戏依赖 {@link MiteMaterialContract}（显式“原方块→材料”，输入注册名）。 */
	private static MiteMaterialContract.Cat canonicalMaterial(BlockState state) {
		// 无游戏依赖的显式“原方块→材料”表（输入注册名），替换几何 isSolid/canBeReplaced/非空 fluidState。
		Identifier key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return MiteMaterialContract.classify(key == null ? null : key.toString());
	}

	@Override
	public boolean isSolidMaterial(int x, int y, int z) {
		// O-056 修法 A：未加载 ⇒ canonical abw.g 读到空气材质（既非 solid 也非 liquid）
		if (!MiteChunkReadiness.ready(this.level, x, z)) {
			return false;
		}

		return canonicalMaterial(this.level.getBlockState(new BlockPos(x, y, z))).isSolid();
	}

	@Override
	public boolean isLiquidMaterial(int x, int y, int z) {
		if (!MiteChunkReadiness.ready(this.level, x, z)) {
			return false; // O-056 修法 A：同上（空气材质）
		}

		return canonicalMaterial(this.level.getBlockState(new BlockPos(x, y, z))).isLiquid();
	}

	@Override
	public boolean isAirOrPassable(int x, int y, int z, boolean includeLiquid) {
		if (!validY(y)) {
			return true;
		}

		// canonical abw.isAirOrPassableBlock:5537-5555 在 !f(x,y,z)（未加载）时判 false（O-056 修法 A）
		if (!MiteChunkReadiness.ready(this.level, x, z)) {
			return false;
		}

		BlockState state = this.level.getBlockState(new BlockPos(x, y, z));

		if (state.isAir()) {
			return true;
		}

		if (!includeLiquid && !state.getFluidState().isEmpty()) {
			return false;
		}

		// abw:5537-5552 tests aqz.isSolid, not material solidity or
		// modern collision geometry. afm:208 uses this to extend vertical logs.
		if (state.is(Blocks.WATER) || state.is(Blocks.LAVA) || state.is(Blocks.COBWEB)
				|| state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.DEAD_BUSH)
				|| MiteBlocks.isR196Flower(state)
				|| state.is(Blocks.BROWN_MUSHROOM) || state.is(Blocks.RED_MUSHROOM)
				|| state.is(Blocks.SUGAR_CANE)) {
			// apc:450-451, arp:30-31, BlockPlant:82-83, aqe:117-118.
			return true;
		}
		if (state.is(Blocks.SNOW)) {
			// arf:202-203: depth > 1 is solid, including partial snow layers.
			return state.getValue(SnowLayerBlock.LAYERS) == 1;
		}
		if (state.is(Blocks.LILY_PAD) || state.is(Blocks.CACTUS)
				|| state.is(Blocks.STONE) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
				|| state.is(Blocks.BEDROCK) || state.is(Blocks.SAND) || state.is(Blocks.GRAVEL)
				|| state.is(Blocks.SANDSTONE) || state.is(Blocks.CLAY) || state.is(Blocks.ICE)
				|| state.is(Blocks.SNOW_BLOCK) || logSpecies(state.getBlock()) >= 0
				|| state.is(Blocks.OAK_LEAVES) || state.is(Blocks.SPRUCE_LEAVES)
				|| state.is(Blocks.BIRCH_LEAVES) || state.is(Blocks.JUNGLE_LEAVES)) {
			// aro:56-57 overrides BlockPlant; ang inherits aqz:2180-2181.
			// Natural full blocks/logs/leaves also inherit the default true rule.
			return false;
		}
		// Unmapped blocks retain the existing modern approximation.
		return !state.isSolid();
	}

	@Override
	public int getSkylight(int x, int y, int z) {
		if (!validY(y)) {
			return 0;
		}

		return this.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, new BlockPos(x, y, z));
	}

	@Override
	public int getHeight(int x, int z) {
		// canonical abw.f(x,z):1418-1429 = adr.b:415-417（高度图 f[] = calcHeightMapValue:437-448：
		// 最高 aqz.u[id] > 0 的 y+1）。域外 / 区块未就绪 → 0；纵向域是 R196 固定 0..255（A-46 已收口）。
		return MiteAiWorld.surfaceHeight(this.level, x, z);
	}

	/** Keep afm's 0..255 scan inside the live dimension height contract. */
	private boolean validY(int y) {
		return y >= this.level.getMinY() && y <= this.level.getMaxY();
	}

	@Override
	public boolean isFreezing(int x, int z) {
		// canonical acq.isFreezing:247-248 = this.F <= 0.15F（含等号；原 < 阈值边界错误）。
		Integer biomeId = canonicalBiomeId(x, z);
		if (biomeId != null) {
			return MiteBiomeCatalog.get(biomeId).temperature <= 0.15F;
		}
		// 列数据不可用 ⇒ **确定性、同种子的兜底点查**（canonical acs.b(x,z) → act.a 细层，与持久化列同源）；
		// 不再先读生成期 level.getBiome（原实现可能越界/递归 —— 见 mainline-open.md §01 登记项）。
		Integer fallbackId = MiteBiomeSource.fallbackPointBiomeId(this.level.getLevel(), x, z);
		if (fallbackId != null) {
			return MiteBiomeCatalog.get(fallbackId).temperature <= 0.15F;
		}
		Holder<Biome> biome = this.level.getBiome(new BlockPos(x, 0, z));
		return biome.value().getBaseTemperature() <= 0.15F;
	}

	@Override
	public boolean isBlockTopFlatAndSolid(int x, int y, int z) {
		BlockPos pos = new BlockPos(x, y, z);
		return this.level.getBlockState(pos).isFaceSturdy(this.level, pos, Direction.UP);
	}

	@Override
	public boolean isLegalOn(int x, int y, int z, int supportId) {
		BlockPos pos = new BlockPos(x, y, z);
		BlockState state = this.level.getBlockState(pos);
		// afm:123 supplies lake_block even in the upper air half of the lake;
		// afm:129 supplies null. These are not world-based survival checks.
		if (state.is(Blocks.LILY_PAD)) {
			// aro:41-42 -> apc:406-410: still water metadata 0 only.
			return supportId == MiteLakeGenerator.WATER;
		}
		if (state.is(Blocks.SNOW)) {
			// arf:49-52: full depth delegates to snow block's default aqz rule.
			return state.getValue(SnowLayerBlock.LAYERS) == 8;
		}
		if (state.is(Blocks.DEAD_BUSH) || state.is(Blocks.SHORT_GRASS)
				|| state.is(Blocks.FERN)
				|| state.is(Blocks.BROWN_MUSHROOM) || state.is(Blocks.RED_MUSHROOM)
				|| state.is(Blocks.CACTUS) || state.is(Blocks.SUGAR_CANE)
				// anr:48-50（作物 = 仅农田）与 aqq:42-44（茎 = 仅农田）：液体/null 均 false。
				|| state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES)
				|| state.is(MiteBlocks.ONIONS)
				|| state.is(Blocks.MELON_STEM) || state.is(Blocks.PUMPKIN_STEM)
				|| state.is(Blocks.ATTACHED_MELON_STEM) || state.is(Blocks.ATTACHED_PUMPKIN_STEM)
				// BlockPlant:49-51（花 = 仅草/泥土/农田）⇒ R196 花载体由 `mite$isR196Flower` 统一覆盖。
				|| mite$isR196Flower(state)) {
			// BlockPlant:49-50, ant:20-21, apj:124-126,
			// ang:117-118, aqe:83-84: neither liquid nor null is legal.
			return false;
		}
		if (state.isAir() || state.is(Blocks.STONE) || state.is(Blocks.GRASS_BLOCK)
				|| state.is(Blocks.DIRT) || state.is(Blocks.BEDROCK) || state.is(Blocks.SAND)
				|| state.is(Blocks.GRAVEL) || state.is(Blocks.SANDSTONE) || state.is(Blocks.CLAY)
				|| state.is(Blocks.ICE) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.COBWEB)
				|| state.is(Blocks.WATER) || state.is(Blocks.LAVA) || logSpecies(state.getBlock()) >= 0
				|| state.is(Blocks.OAK_LEAVES) || state.is(Blocks.SPRUCE_LEAVES)
				|| state.is(Blocks.BIRCH_LEAVES) || state.is(Blocks.JUNGLE_LEAVES)) {
			// aqz:1520-1521 default isLegalOn returns true; these original
			// classes do not override it (arj/aoz inherit aqg/arh).
			return true;
		}
		// Unmapped blocks still use the existing approximate world check.
		// This boundary is incomplete, not a canonical isLegalOn implementation.
		return state.canSurvive(this.level, pos);
	}

	/** R196 {@code BlockFlowerMulti}(38) 的端口载体：{@code mite:flower_*}（花盆/世界生成共用）。 */
	private static boolean mite$isR196Flower(BlockState state) {
		var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return key.getNamespace().equals("mite") && key.getPath().startsWith("flower_");
	}

	@Override
	public int getBiomeTopBlockId(int x, int z) {
		Integer biomeId = canonicalBiomeId(x, z);
		if (biomeId != null) {
			// afm:148-151 tests only mycelium; every other top becomes grass.
			return MiteBiomeCatalog.get(biomeId).top == MiteLakeGenerator.MYCELIUM
					? MiteLakeGenerator.MYCELIUM : MiteLakeGenerator.GRASS;
		}
		Holder<Biome> biome = this.level.getBiome(new BlockPos(x, 0, z));

		if (biome.is(net.minecraft.world.level.biome.Biomes.MUSHROOM_FIELDS)) {
			return MiteLakeGenerator.MYCELIUM;
		}

		return MiteLakeGenerator.GRASS;
	}

	@Override
	public boolean isLogAxisUpDown(int x, int y, int z) {
		BlockState state = this.level.getBlockState(new BlockPos(x, y, z));

		if (logSpecies(state.getBlock()) < 0) {
			return false; // 仅 canonical 四树种（arj）；现代额外 LOGS 成员不识别：不参与补齐，且 afm 掩码树木保护同样判 LOG，额外原木原状态保护未保证
		}

		return state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y;
	}

	@Override
	public boolean isDesertBiome(int x, int z) {
		Integer biomeId = canonicalBiomeId(x, z);
		if (biomeId != null) {
			// A01-010: canonical aet.java:455,481-492 仅高位水湖分支排除 Desert/DesertHills；独立 DesertRiver 不排除（保留湖体尝试与 Random 消费）
			return biomeId == MiteBiomeSampler.DESERT || biomeId == MiteBiomeSampler.DESERT_HILLS;
		}
		Holder<Biome> biome = this.level.getBiome(new BlockPos(x, 0, z));
		// A01-010: 同上，DESERT_RIVER 不再纳入沙漠判定
		return biome.is(net.minecraft.world.level.biome.Biomes.DESERT)
				|| biome.is(MiteBiomeSource.keyFor(MiteBiomeSampler.DESERT))
				|| biome.is(MiteBiomeSource.keyFor(MiteBiomeSampler.DESERT_HILLS));
	}

	/** afm -> abw.a(x,z) -> adr.s: use the exact persisted x+z*16 column. */
	Integer canonicalBiomeId(int x, int z) {
		var chunk = this.level.getChunk(x >> 4, z >> 4);
		var columns = ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) chunk)
				.getAttached(MiteBiomeColumns.TYPE);
		return columns == null ? null : columns.get((x & 15) + (z & 15) * 16);
	}
}
