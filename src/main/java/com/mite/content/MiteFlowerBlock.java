package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * R196 {@code BlockPlant}/{@code BlockFlowerMulti}（花）的现代等价：十字植物，**非实心**。
 *
 * <p>canonical：
 * <ul>
 *   <li>{@code BlockPlant:9-10} 碰撞箱 {@code (0.5-0.2, 0, 0.5-0.2) → (0.5+0.2, 0.2*3, 0.5+0.2)}
 *       = {@code (0.3,0,0.3)-(0.7,0.6,0.7)}（**无**现代随机水平偏移）；{@code BlockPlant:11}
 *       {@code setMaxStackSize(32)}；{@code BlockPlant:3} {@code setNeverHidesAdjacentFaces}（不遮挡）；</li>
 *   <li>{@code BlockPlant:49-51} {@code isLegalOn} = 下方 {@code grass(z)} / {@code dirt(A)} / {@code farmland(aF)}；</li>
 *   <li>{@code BlockPlant:19-46} 光照门：{@code ignoresLightCheckIfUnderOpenSky()} 为真时**见天即忽略**；
 *       否则 {@code getMinAllowedLightValue()=8} / {@code getMaxAllowedLightValue()=15}（{@code world.m} 为天光/方块光组合，减暗值为 0）。</li>
 * </ul>
 *
 * <p><b>已接</b>：① 周期性合法性检查（R196 {@code updateTick} 销毁非法花，见 {@link #randomTick}）；
 * ② {@code BlockPlant:68-75} 被牛以外实体踩踏即破坏（{@code dropsAsSelfWhenTrampled}，见 {@link #entityInside}）。
 * ③ {@code getPatchSize=64} 属世界生成，由生成侧按 patchSize 落地。
 */
public final class MiteFlowerBlock extends VegetationBlock {
	/** R196 {@code BlockPlant:10} 基类默认箱：{@code (0.3,0,0.3)-(0.7,0.6,0.7)}。 */
	private static final VoxelShape DEFAULT_SHAPE = Block.box(4.8, 0.0, 4.8, 11.2, 9.6, 11.2);

	/** R196 {@code BlockFlowerMulti:61-79} 的逐子类型箱（宽 0.2/0.3，高按种）。 */
	private final VoxelShape shape;
	/** R196 {@code BlockPlant:24}。 */
	private static final int MIN_LIGHT = 8;
	/** R196 {@code BlockPlant:28}。 */
	private static final int MAX_LIGHT = 15;

	/** R196 {@code acq.c}（Plains）.F = 0.8F（{@code acq.java:10}）：{@code BlockFlowerMulti:126} 的阈值。 */
	private static final float PLAINS_TEMPERATURE = 0.8F;
	/** R196 {@code acq.t}（ForestHills）.F = 0.7F（{@code acq.java:26}）：{@code BlockFlowerMulti:129} 的阈值。 */
	private static final float FOREST_HILLS_TEMPERATURE = 0.7F;
	/** {@code -2} = 尚未解析；{@code -1} = 无 subtype（{@code aqz.ai} 蒲公英等）。 */
	private volatile int r196Subtype = -2;

	public MiteFlowerBlock(BlockBehaviour.Properties properties) {
		this(properties, 0.2, 0.6);
	}

	/**
	 * @param halfWidth 半宽（R196 {@code BlockFlowerMulti:63,67} 的 {@code width}）
	 * @param height   箱高（R196 逐子类型：0.6 / 0.75 / 0.8125 / 0.875）
	 */
	public MiteFlowerBlock(BlockBehaviour.Properties properties, double halfWidth, double height) {
		// BlockPlant:15-16 -> akc.k/n -> mobility 1; set before BlockState caches its reaction.
		super(properties.pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
		this.shape = Block.box((0.5 - halfWidth) * 16.0, 0.0, (0.5 - halfWidth) * 16.0,
				(0.5 + halfWidth) * 16.0, height * 16.0, (0.5 + halfWidth) * 16.0);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return this.shape == null ? DEFAULT_SHAPE : this.shape;
	}

	/** R196 {@code BlockPlant.isLegalOn:49-51}（仅草/泥土/农田；不含现代 {@code #supports_vegetation} 的 podzol/mycelium 等）。 */
	@Override
	protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
		return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.FARMLAND);
	}

	/**
	 * R196 {@code BlockPlant.isLegalAt:42-46} + {@code ignoresLightCheckIfUnderOpenSky:19-21} + {@code isLightLevelSuitable:31-40}。
	 *
	 * <p>F-0085 收口：两处口径改为与 canonical 同一函数，不再走现代近似——
	 * <ul>
	 *   <li>{@code world.l(x,y,z)}（本列见天）**不是** 现代 {@code LevelReader.canSeeSky}：后者的
	 *       {@code MOTION_BLOCKING} 高度图按实心/流体口径播种，而 R196 高度图由 {@code aqz.u[]}（遮光值）播种
	 *       （{@code abw:1350-1352} → {@code adr.d:1313-1315}）。这里复用 {@link MiteMushroomLegality#seesSkyByOpacity}
	 *       的遮光值扫描（同一 canonical 口径，且只依赖 {@link LevelReader}，世界生成期 {@code WorldGenRegion} 同样可用）；</li>
	 *   <li>{@code world.m(x,y,z)}（组合光）**不扣昼夜**且非主世界忽略天空光，用
	 *       {@link MiteMushroomLegality#combinedLight}（{@code abw.m:1354-1364} → {@code adr.c:1125-1146}）；
	 *       原先直接取 {@code max(getBrightness(BLOCK), getBrightness(SKY))}，在非主世界会错误地取到天空光。</li>
	 * </ul>
	 */
	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		if (!super.canSurvive(state, level, pos)) {
			return false;
		}

		// BlockFlowerMulti:152-155 isLegalAt = isBiomeSuitable(world.a(x,z), metadata) && super.isLegalAt。
		if (!this.mite$r196BiomeSuitable(level, pos)) {
			return false;
		}

		// BlockPlant:43-44：ignoresLightCheckIfUnderOpenSky 为真（BlockPlant:19-21）⇒ 见天即忽略光照门。
		if (MiteMushroomLegality.seesSkyByOpacity(level, pos)) {
			return true;
		}

		// BlockPlant:31-40：world.m(x,y,z) 落在 [getMinAllowedLightValue, getMaxAllowedLightValue] = [8,15]。
		boolean nonOverworld = level instanceof net.minecraft.world.level.Level lvl
				&& !lvl.dimension().equals(net.minecraft.world.level.Level.OVERWORLD);
		int light = MiteMushroomLegality.combinedLight(level, pos, nonOverworld);
		return light >= MIN_LIGHT && light <= MAX_LIGHT;
	}

	/**
	 * R196 {@code BlockPlant.onNotLegal:53-61}（FS-CONTENT-06）：
	 * 无玩家 16 格内 → {@code world.i(x,y,z)} 静默删除；有玩家 → 父类 {@code aqz:1092-1099} 掉落 + 删除。
	 *
	 * <p>现代 {@code VegetationBlock.updateShape} 只返回 AIR，随后 {@code Block.updateOrDestroy} 以
	 * {@code destroyBlock(drop=(flags & 32) == 0)} 处理，常规邻居更新 flags 不含 32 ⇒ 一律掉落。这里补上
	 * 「16 格内无玩家 ⇒ 先静默移除再返回 AIR」：{@code Level.destroyBlock} 对已是空气的位置直接返回
	 * （{@code Level.java:274-278}）⇒ 不再生成掉落物，等价 {@code world.i(x,y,z)}。
	 */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (!state.canSurvive(level, pos) && level instanceof net.minecraft.server.level.ServerLevel serverLevel
				&& serverLevel.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 16.0, false) == null) {
			serverLevel.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); // world.i(x,y,z)
		}

		return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
	}

	/**
	 * R196 {@code aqz.updateTick} → {@code isLegalAt} 失败时 {@code onNotLegal}（{@code BlockPlant:53-61}）：
	 * 16 格内无玩家 ⇒ 静默删除（{@code world.i}）；有玩家 ⇒ 掉落自身并删除。
	 *
	 * <p>现代 {@code VegetationBlock} 不随机刻，非法花会长期留存；此处补周期检查。
	 */
	@Override
	protected void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
			RandomSource random) {
		if (state.canSurvive(level, pos)) {
			return;
		}

		if (level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 16.0, false) == null) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); // world.i(x,y,z)
		} else {
			level.destroyBlock(pos, true);
		}
	}

	/**
	 * R196 {@code BlockFlowerMulti.isBiomeSuitable:112-132}（子类型 → 生物群系门）。
	 *
	 * <p>canonical 原文（{@code subtype} 为 {@code BlockFlowerMulti} 的元数据子类型）：
	 * <pre>
	 * if (types[subtype] == null) return false;                      // :119-121
	 * if (subtype == 2 &amp;&amp; !biome.isSwampBiome()) return false;       // :122-123
	 * if (biome.isSwampBiome() &amp;&amp; subtype != 2) return false;        // :124-125
	 * if (subtype == 1 &amp;&amp; biome.F &lt;= acq.c.F) return false;         // :126-127（Plains 0.8F）
	 * if ((subtype == 5 || subtype == 7) &amp;&amp; biome.F &lt; acq.t.F) return false; // :129（ForestHills 0.7F）
	 * if (biome.isJungleBiome() &amp;&amp; subtype == 8) return false;        // :129
	 * </pre>
	 * 其中 {@code isSwampBiome:259-261} = Swampland/SwampRiver（id 6/25），
	 * {@code isJungleBiome:251-253} = Jungle/JungleHills/JungleRiver（id 21/22/24），
	 * 与 {@link MiteBiomeCatalog#isSwamp}/{@link MiteBiomeCatalog#isJungle} 同一 id 集合；
	 * 群系温度取 canonical 目录（{@code acq.java:10/26}）。
	 *
	 * <p><b>A01-025 收口</b>：canonical {@code BlockFlowerMulti.canOccurAt:134-137} 用的是**实际落点**
	 * 群系（{@code world.a(x,z)}），而 {@code aff.java:22} 对每个候选（含中心 ±8 偏移后的落点）都调用
	 * {@code canOccurAt} ⇒ 世界生成期同样要复核落点群系，不能只在运行期 {@code Level} 上判。故此处：
	 * ① 抽出纯函数 {@link #r196BiomeSuitable(int, Integer)} 供生成侧复用；
	 * ② {@code WorldGenRegion}（{@link net.minecraft.world.level.WorldGenLevel}）也用逐列
	 * {@code MiteBiomeColumns} 解析落点群系复核（区块不在生成区缓存内时按「未登记」放行，保守不新增崩溃路径）。
	 */
	private boolean mite$r196BiomeSuitable(LevelReader level, BlockPos pos) {
		int subtype = this.mite$r196FlowerSubtype();
		if (subtype < 0) {
			return true;
		}

		if (level instanceof net.minecraft.world.level.Level real) {
			return r196BiomeSuitable(subtype, MiteAgricultureClimate.biomeId(real, pos));
		}

		if (level instanceof net.minecraft.world.level.WorldGenLevel region
				&& region.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
			return r196BiomeSuitable(subtype, new MiteLakeWorldAdapter(region).canonicalBiomeId(pos.getX(), pos.getZ()));
		}

		return true;
	}

	/**
	 * canonical {@code BlockFlowerMulti.isBiomeSuitable:112-132} 的纯函数版（生成期/运行期共用）。
	 *
	 * @param subtype {@code BlockFlowerMulti} 子类型；{@code < 0} = 蒲公英等非 {@code BlockFlowerMulti}（不判群系）
	 * @param biomeId R196 群系 id（生成期取逐列 {@code MiteBiomeColumns}，运行期取 {@code MiteBiomeColumns} 同源）；
	 *                {@code null} / 目录未登记（非 MITE 群系）⇒ 不额外拒绝
	 */
	static boolean r196BiomeSuitable(int subtype, Integer biomeId) {
		if (subtype < 0 || biomeId == null) {
			return true;
		}

		MiteBiomeCatalog.Entry biome = MiteBiomeCatalog.find(biomeId);
		if (biome == null) {
			return true; // 目录内无此 id（非 MITE 群系）：不额外拒绝，交由上游 onNotLegal 口径
		}

		boolean swamp = MiteBiomeCatalog.isSwamp(biomeId);
		boolean jungle = MiteBiomeCatalog.isJungle(biomeId);
		float temperature = biome.temperature;
		if (subtype == 2 && !swamp) {
			return false;
		}
		if (swamp && subtype != 2) {
			return false;
		}
		if (subtype == 1 && temperature <= PLAINS_TEMPERATURE) {
			return false;
		}
		if ((subtype == 5 || subtype == 7) && temperature < FOREST_HILLS_TEMPERATURE) {
			return false;
		}
		return !jungle || subtype != 8;
	}

	/**
	 * {@code BlockFlowerMulti} 子类型（{@code types[]} 下标，{@code BlockFlowerMulti:61-79}）。
	 *
	 * <p>端口以「一种花一个方块」承载 {@code aqz.aj}（BlockFlowerMulti, 6 子类型）与 {@code aqz.ai}
	 * （蒲公英），方块本身不再带元数据，故子类型由注册名反查（注册表在构造期尚未就绪，故懒解析并缓存）：
	 * rose 0 / orchid 1 / allium 2 / tulip 5 / dahlia 7 / daisy 8，其余（含 dandelion）= -1 不判群系。
	 * 该映射与 {@code MiteBiomeDecorator.redFlower}（:494-504）及 {@code MiteBlocks.registerFlowerBlock}
	 * 的箱高表（:195-218）逐项一致。
	 */
	private int mite$r196FlowerSubtype() {
		int cached = this.r196Subtype;
		if (cached != -2) {
			return cached;
		}

		String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this).getPath();
		int resolved = switch (path) {
			case "flower_rose" -> 0;
			case "flower_orchid" -> 1;
			case "flower_allium" -> 2;
			case "flower_tulip" -> 5;
			case "flower_dahlia" -> 7;
			case "flower_daisy" -> 8;
			default -> -1;
		};
		this.r196Subtype = resolved;
		return resolved;
	}
}
