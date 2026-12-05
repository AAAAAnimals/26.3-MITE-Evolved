package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * canonical {@code apj.isLegalAt:119-121}（蘑菇成长/施肥合法性门；{@code ItemManure:15-18} 与
 * {@code apj.tryGrowGiantMushroom:162-165} 均调用）。
 *
 * <p>canonical 链（{@code apj → BlockPlant → aqz}，**不含 {@code aof}**）：
 * <ul>
 *   <li>{@code apj.isLegalAt:120} = {@code (world.t.g || !world.l(x,y,z)) && super.isLegalAt}；
 *       {@code world.t.g} = {@code !is_overworld}（{@code aei:21-45}）；{@code world.l} 是**本列高度图见天**判断
 *       （{@code abw:1350-1352} → {@code adr.d:1313-1315}），经 {@link MiteOutdoors#columnSeesSky}，**非** 49 格 {@code isOutdoors}；</li>
 *   <li>{@code BlockPlant.isLegalAt:43-46} = {@code aqz.isLegalAt(...) && (ignoresLightCheckIfUnderOpenSky() && world.l || isLightLevelSuitable)}；
 *       {@code apj.ignoresLightCheckIfUnderOpenSky()=false}（{@code apj:138-141}）；</li>
 *   <li>{@code aqz.isLegalAt:1516-1518} → 蘑菇 {@code apj.isLegalOn} 下方方块条件；</li>
 *   <li>{@code BlockPlant.isLightLevelSuitable:31-40} 用 {@code world.m}（组合光 {@code max(天空光,方块光)}，{@code abw.m:1354-1364}）。</li>
 * </ul>
 *
 * <p><b>世界对象口径（F-0372）</b>：R196 只有单一 {@code abw} 世界对象，世界生成期与运行期用**同一套**合法性
 * （生成期同样经 {@code aqz.canBePlacedAt:1524-1528}/{@code isLegalAt:1516-1518}）；现代把生成期拆成
 * {@code WorldGenRegion}（{@code LevelReader}），故本类所有判定收 {@link LevelReader} + 显式 {@code nonOverworld}，
 * 由调用方给世界对象与维度（见 {@code MushroomNaturalGrowthMixin} 的 {@code canSurvive}）。
 *
 * <p><b>近似标注</b>：{@code world.l}/{@code world.h} 经 {@code WORLD_SURFACE}（u[] 语义差异见 {@link MiteOutdoors} 类注释，待核对）；
 * {@code world.m} 经 {@code getBrightness(BLOCK)} +（主世界）{@code getBrightness(SKY)} 取 max（不扣昼夜）；{@code aqz.t[]}→{@code state.isSolid()}；{@code is_solid}/{@code u[]} 表未对齐。不据此宣称完整等价。
 */
public final class MiteMushroomLegality {
	private MiteMushroomLegality() {
	}

	/** canonical {@code apk.getLightValueTolerance:39-41}=13（棕蘑菇上限）。 */
	private static final int BROWN_MUSHROOM_LIGHT_TOLERANCE = 13;

	/** apj:98-115, aqz:1524-1526: placement-only outdoors/neighbour gates precede legality. */
	public static boolean canBePlacedAt(Level level, BlockPos pos, BlockState state) {
		return canBePlacedAt(level, !level.dimension().equals(Level.OVERWORLD), pos, state);
	}

	/**
	 * canonical {@code aqz.canOccurAt:1529-1531} = {@code world.c(x,y,z) && this.canBePlacedAt(...)}
	 * —— {@code aff.java:22} 生成期候选的**唯一**接受门（A01-024：蘑菇生成不能只做 {@code canSurvive}）。
	 *
	 * <p>R196 只有单一 {@code abw} 世界对象，生成期与运行期同一套判定；现代生成期读者是
	 * {@code WorldGenRegion}（{@link LevelReader}）。{@code nonOverworld} 即 canonical {@code world.t.g}
	 * （{@code = !is_overworld}，{@code aei:21-45}）。
	 */
	public static boolean canOccurAt(LevelReader level, boolean nonOverworld, BlockPos pos, BlockState state) {
		return level.isEmptyBlock(pos) && canBePlacedAt(level, nonOverworld, pos, state);
	}

	/** canonical {@code apj.canBePlacedAt:97-116}（{@link LevelReader} 版：生成期 {@code WorldGenRegion} 同口径）。 */
	public static boolean canBePlacedAt(LevelReader level, boolean nonOverworld, BlockPos pos, BlockState state) {
		if (state.is(Blocks.RED_MUSHROOM)) {
			// apj:99-110：红蘑菇（aqz.al）须「户外」，且 3×3（同 y）内不得存在**见天**的可通行方块（需遮顶）。
			if (!MiteOutdoors.isOutdoors(level, nonOverworld, pos)) return false;
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
				BlockPos adjacent = pos.offset(x, 0, z);
				if (MiteOutdoors.isAirOrPassableBlock(level, adjacent.getX(), adjacent.getY(), adjacent.getZ(), false)
						&& seesSkyByOpacity(level, adjacent)) return false;
			}
		} else if (state.is(Blocks.BROWN_MUSHROOM) && MiteOutdoors.isOutdoors(level, nonOverworld, pos)) return false;
		return isLegalAt(level, nonOverworld, pos, state);
	}

	/** 运行期入口：维度取自 {@code Level} 自身（canonical {@code aei.g} = {@code !is_overworld}，{@code aei:44}）。 */
	public static boolean isLegalAt(Level level, BlockPos pos, BlockState state) {
		return isLegalAt(level, !level.dimension().equals(Level.OVERWORLD), pos, state);
	}

	/**
	 * canonical {@code apj.isLegalAt:120} + {@code BlockPlant.isLegalAt:43-46} + {@code apj.isLegalOn:124-135}
	 * + {@code BlockPlant.isLightLevelSuitable:31-40}；世界对象取 {@link LevelReader}，
	 * 使世界生成期（{@code WorldGenRegion}）也走同一套规则。
	 */
	public static boolean isLegalAt(LevelReader level, boolean nonOverworld, BlockPos pos, BlockState state) {
		// canonical apj.isLegalAt:120：world.t.g（= !is_overworld，aei:44）|| !world.l(x,y,z)（本列不见天）——蘑菇需遮光。
		// 注意：world.l 是本列高度图见天判断（abw:1350-1352 → adr.d:1313-1315），**不是** abw.isOutdoors 49 格算法。
		if (!nonOverworld && seesSkyByOpacity(level, pos)) {
			return false;
		}
		// canonical aqz.isLegalAt:1516-1518 → apj.isLegalOn:124-135（下方方块条件）。
		if (!isLegalOn(level, pos, state)) {
			return false;
		}
		// canonical BlockPlant.isLightLevelSuitable:31-40 + apj.getMaxAllowedLightValue:148-151
		//（棕 ak→13；红 al→15，且 min<1 && max>14 直接 true）；world.m 为组合光（见 combinedLight）。
		return lightLevelSuitable(level, nonOverworld, pos, state.is(Blocks.BROWN_MUSHROOM));
	}

	/**
	 * canonical {@code BlockPlant.onNotLegal:53-61}（蘑菇未覆写 ⇒ 走 BlockPlant 版）：
	 * {@code world.getClosestPlayer(x+0.5,y+0.5,z+0.5,16.0,false) == null} ⇒ {@code world.i(x,y,z)}（**静默移除、无掉落**）；
	 * 否则 {@code super.onNotLegal}（{@code aqz.onNotLegal:1092-1100}：{@code dropBlockAsEntityItem(BlockBreakInfo.setWasNotLegal)} + {@code world.i}）。
	 * 现代等价：{@code getNearestPlayer(...,16.0,false) == null} ⇒ {@code setBlock(AIR, 2)}；否则 {@code destroyBlock(pos, true)}。
	 */
	public static void removeAsNotLegal(Level level, BlockPos pos) {
		if (level.getNearestPlayer(pos.getX() + 0.5F, pos.getY() + 0.5F, pos.getZ() + 0.5F, 16.0, false) == null) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		} else {
			level.destroyBlock(pos, true);
		}
	}

	/**
	 * canonical {@code BlockPlant.isLightLevelSuitable:31-40} + {@code apj.getMaxAllowedLightValue:148-151}：
	 * 棕蘑菇（{@code ak}）上限 13；红蘑菇（{@code al}）max=15 且 {@code min<1 && max>14} → 直接 true。
	 * 组合光经 {@link #combinedLight}（{@code world.m}），供 legality 与菌丝检查共用。
	 */
	static boolean lightLevelSuitable(LevelReader level, BlockPos pos, boolean brownMushroom) {
		// 运行期调用方（Level）维度自明；生成期（WorldGenRegion）须用下面的显式 nonOverworld 重载。
		boolean nonOverworld = level instanceof Level lvl && !lvl.dimension().equals(Level.OVERWORLD);
		return lightLevelSuitable(level, nonOverworld, pos, brownMushroom);
	}

	/** 带显式 {@code nonOverworld}（canonical {@code world.t.g}）的版本：生成期不能从 {@code LevelReader} 反推维度。 */
	static boolean lightLevelSuitable(LevelReader level, boolean nonOverworld, BlockPos pos, boolean brownMushroom) {
		int max = brownMushroom ? BROWN_MUSHROOM_LIGHT_TOLERANCE : 15;
		if (max > 14) {
			return true;
		}
		return combinedLight(level, pos, nonOverworld) <= max;
	}

	/**
	 * canonical {@code abw.m:1354-1364} → {@code adr.c:1125-1146}：组合光 = {@code max(主世界天空光, 方块光)}，
	 * 固定参数 0（**不扣昼夜** {@code skyDarken}）；非主世界忽略天空光；{@code y<0 → 0}；{@code y>=256 → 按 255}。
	 *
	 * <p>包内共享：蘑菇（{@code apj}/{@code BlockPlant}）与花（{@code BlockFlowerMulti}）用的是同一个
	 * {@code world.m}，故花侧直接复用本方法（F-0085 的第二条剩余项）。
	 *
	 * <p>不使用单参数 {@code getMaxLocalRawBrightness(pos)}（其内部扣 {@code getSkyDarken()}，非 R196 语义）；
	 * 直接读 {@code LightLayer.BLOCK}，主世界再读 {@code LightLayer.SKY} 取 max。
	 *
	 * <p><b>近似标注</b>：{@code hasChunkAt}（现代加载判定）与 canonical {@code adr.is_empty}（区块存在但空占位）
	 * 语义不完全一致；此处仅以“未加载 → 0”作保守适配，待核对。
	 */
	static int combinedLight(LevelReader level, BlockPos pos, boolean nonOverworld) {
		int y = pos.getY();
		if (y < 0) {
			return 0; // canonical abw.m:1354-1356
		}
		BlockPos p = new BlockPos(pos.getX(), Math.min(y, 255), pos.getZ()); // canonical：y>=256 按 255
		if (!level.hasChunkAt(p)) {
			return 0; // 保守：未加载区块 → 0（canonical 空区块 0）
		}
		int block = level.getBrightness(LightLayer.BLOCK, p);
		if (nonOverworld) {
			return block; // canonical adr.c：非主世界 t.g → 天空光按 0，只取方块光
		}
		int sky = level.getBrightness(LightLayer.SKY, p);
		return Math.max(block, sky); // canonical：max(skylight, blocklight)，参数 0
	}

	/**
	 * canonical {@code abw.l:1350-1352} → {@code adr.d:1313-1315}：本列「见天」= 高度图由 **{@code aqz.u[] 遮光值}**
	 * 播种（第一个 {@code u != 0} 的方块决定列高）。现代 {@code Heightmap.Types.WORLD_SURFACE} 用的是**实心/流体**
	 * 口径（{@code getLightDampening()} 无关）⇒ O-141/05-05 改为**按遮光值自算**：从 y+1 向上找第一个
	 * {@code getLightDampening() > 0} 的方块；找不到即见天。
	 *
	 * <p>登记：R196 高度图按区块缓存、只对已更新列有效；端口逐次扫描（语义等价，成本可忽略；蘑菇判定低频）。
	 */
	static boolean seesSkyByOpacity(LevelReader level, BlockPos pos) {
		// adr.d:1313-1315 compares y to the height above the highest aqz.u>0 block, in 0..255.
		if (level instanceof Level world) return MiteAiWorld.canSeeSky(world, pos);
		if (!level.hasChunkAt(pos)) return false;
		int height = 0;
		for (int y = 255; y >= 0; y--) {
			if (MiteBlockProperties.lightOpacity(level.getBlockState(new BlockPos(pos.getX(), y, pos.getZ()))) > 0) {
				height = y + 1;
				break;
			}
		}
		return pos.getY() >= height;
	}

	/**
	 * canonical {@code apj.isLegalOn:124-135}：下方须为不透明标准立方（{@code aqz.t[]}）或农田，且非沙/粘土；
	 * 红蘑菇须草方块（{@code aqz.z}）；棕蘑菇须 stone/gravel/dirt/farmland/mycelium
	 * （{@code aqz.y/K/A/aF/bD}）。
	 *
	 * <p>{@code aqz.t[]}（{@code isAlwaysOpaqueStandardFormCube}，{@code aqz:460}）端口映射 =
	 * {@link MiteBlockProperties#opaqueStandardFormCube}（{@code state.isSolidRender()}，见该类口径说明）
	 * —— **不再**用 {@code state.isSolid()} 近似（后者几何启发式与 `t[]` 语义不同）；{@code aqz.y}(id1,stone)
	 * 等按注册名映射。
	 */
	private static boolean isLegalOn(LevelReader level, BlockPos pos, BlockState state) {
		BlockState below = level.getBlockState(pos.below());
		if (!MiteBlockProperties.opaqueStandardFormCube(below) && !below.is(Blocks.FARMLAND)) {
			return false; // canonical：t[below]（不透明标准立方）或农田
		}
		if (below.is(Blocks.SAND) || below.is(Blocks.CLAY)) {
			return false; // canonical：排除 aqz.J(沙)/aqz.bb(粘土)
		}
		if (state.is(Blocks.RED_MUSHROOM)) {
			return below.is(Blocks.GRASS_BLOCK); // canonical：aqz.z(草方块)
		}
		// 棕蘑菇：aqz.y(stone)/K(gravel)/A(dirt)/aF(farmland)/bD(mycelium)。
		// apj:134 不限 K 的 metadata；aoo:82-106 的 metadata 2 在端口独立注册为下界沙砾。
		return below.is(Blocks.STONE) || below.is(Blocks.GRAVEL) || below.is(MiteBlocks.NETHER_GRAVEL)
				|| below.is(Blocks.DIRT) || below.is(Blocks.FARMLAND) || below.is(Blocks.MYCELIUM);
	}
}
