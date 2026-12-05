package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

/**
 * canonical {@code abw.isOutdoors:5561-5778}（入口 {@code abw:5780-5782}）的集中适配点。
 *
 * <p>R196 是一个 7x7（{@code boolean[49]}，对应 dx,dz∈[-3,3]）判定：以 {@code isAirOrPassableBlock} 与地形高度
 * {@code h(x,z)} 递归检查上方/侧向通路；非主世界（{@code t.g = !is_overworld}）直接返回 false。
 *
 * <p><b>现代映射与语义差异（集中核对）</b>：
 * <ul>
 *   <li>{@code isAirOrPassableBlock(x,y,z,false)} → {@link #isAirOrPassable}（{@code y<0||y>255} 越界→true；
 *       未加载区块→false；空气→true；液体→false；否则 {@code !MiteBlockSolidity.isSolid(state)}）；</li>
 *   <li><b>isSolid（工单 B01 已收口）</b>：R196 {@code aqz.isSolid(acf,x,y,z):2234-2240} = {@code isAlwaysSolid ? true :
 *       (isNeverSolid ? false : is_solid[metadata])}，而 {@code is_solid[]} 由 {@code aqz:2180-2182} 基类**恒 true**
 *       + 全部 22 处覆写（18 常量 false、{@code aro} true、{@code aog}(栅栏门)/{@code arf}(雪层) 状态相关）填出
 *       ⇒ **默认实心**。端口统一到 {@link MiteBlockSolidity}（显式表 + 状态规则）；**禁止**回退现代
 *       {@code state.isSolid()}（几何启发式）或 {@code isCollisionShapeFullBlock}（仅整方块）。</li>
 *   <li><b>高度列（A-21 已收口）</b>：R196 {@code abw.h(x,z):2424-2426} = {@code adr.d(x&15,z&15):1592-1595}
 *       ⇒ {@code getPrecipitationHeightNew:1551-1589}（{@code MITEConstant.useNewPrecipitationHeightDetermination()}
 *       恒 true，{@code MITEConstant:73-75}）：自上而下第一个**阻挡降水**方块（{@code aqz.blocksPrecipitation:2196-2198}
 *       = {@code isLiquid() || isStandardFormCube && isSolid}，外加各处覆写）的 y+1；空区块 0；整列无命中 -1。
 *       <b>注意</b>：{@code aqz.u[blockId] > 0} 的高度图（{@code adr.calcHeightMapValue:437-448}、{@code adr.b:415-417}）
 *       是**另一个函数**，只服务 {@code abw.f(x,z):1418-1429}（自然树等）与 {@code adr.d(x,y,z):1313-1315}
 *       （见天判定，{@link #columnSeesSky}）。现代 {@code Heightmap.Types.WORLD_SURFACE} 用 NOT_AIR，既不等于
 *       降水高度也不等于 u[] 高度图（torch 等 u==0 方块会被计入）。</li>
 *   <li>维度短路 {@code t.g} → {@code !dimension().equals(Level.OVERWORLD)}。</li>
 * </ul>
 *
 * <p><b>近似标注</b>：无（{@code isSolid} 见工单 B01；高度列见 A-21/A-46）。
 */
public final class MiteOutdoors {
	private MiteOutdoors() {
	}

	/** canonical {@code abw.isOutdoors(x,y,z)} = {@code isOutdoors(x,y,z,true)}。 */
	public static boolean isOutdoors(Level level, BlockPos pos) {
		return isOutdoors(level, !level.dimension().equals(Level.OVERWORLD), pos.getX(), pos.getY(), pos.getZ(), true);
	}

	/**
	 * canonical {@code abw.isOutdoors:5561-5778} 的 {@link LevelReader} 版本（A01-024）。
	 *
	 * <p>R196 只有单一 {@code abw} 世界对象 ⇒ 世界生成期（现代 {@code WorldGenRegion}）与运行期是**同一套**
	 * 判定；本重载让生成期也能跑 {@code apj.canBePlacedAt:100} 的红蘑菇「户外 + 3×3 遮顶」与棕蘑菇「非户外」门。
	 * {@code nonOverworld} 即 canonical {@code world.t.g}（{@code = !is_overworld}，{@code aei:21-45}）。
	 */
	public static boolean isOutdoors(LevelReader level, boolean nonOverworld, BlockPos pos) {
		return isOutdoors(level, nonOverworld, pos.getX(), pos.getY(), pos.getZ(), true);
	}

	private static boolean isOutdoors(LevelReader level, boolean nonOverworld, int x, int y, int z, boolean initialCall) {
		// canonical abw.isOutdoors:5561-5564：t.g（= !is_overworld，aei:21-45）直接 false。
		if (nonOverworld) {
			return false;
		}

		boolean[] c = new boolean[49];

		// canonical :5566-5575：初始调用时先递归检查上方 1/2 格。
		if (initialCall && isAirOrPassable(level, x, y + 1, z)) {
			if (isOutdoors(level, nonOverworld, x, y + 1, z, false)) {
				return true;
			}
			if (isAirOrPassable(level, x, y + 2, z) && isOutdoors(level, nonOverworld, x, y + 2, z, false)) {
				return true;
			}
		}

		if (isAirOrPassable(level, x, y, z) && height(level, x, z) <= y) {
			return true;
		}

		if (isAirOrPassable(level, x + 1, y, z)) {
			if (height(level, x + 1, z) <= y) {
				return true;
			}
			c[18] = true;
			c[26] = true;
			c[32] = true;
		}
		if (isAirOrPassable(level, x - 1, y, z)) {
			if (height(level, x - 1, z) <= y) {
				return true;
			}
			c[16] = true;
			c[22] = true;
			c[30] = true;
		}
		if (isAirOrPassable(level, x, y, z + 1)) {
			if (height(level, x, z + 1) <= y) {
				return true;
			}
			c[30] = true;
			c[38] = true;
			c[32] = true;
		}
		if (isAirOrPassable(level, x, y, z - 1)) {
			if (height(level, x, z - 1) <= y) {
				return true;
			}
			c[16] = true;
			c[10] = true;
			c[18] = true;
		}

		if (c[18] && isAirOrPassable(level, x + 1, y, z - 1)) {
			if (height(level, x + 1, z - 1) <= y) {
				return true;
			}
			c[11] = true;
			c[19] = true;
		}
		if (c[32] && isAirOrPassable(level, x + 1, y, z + 1)) {
			if (height(level, x + 1, z + 1) <= y) {
				return true;
			}
			c[33] = true;
			c[39] = true;
		}
		if (c[30] && isAirOrPassable(level, x - 1, y, z + 1)) {
			if (height(level, x - 1, z + 1) <= y) {
				return true;
			}
			c[29] = true;
			c[37] = true;
		}
		if (c[16] && isAirOrPassable(level, x - 1, y, z - 1)) {
			if (height(level, x - 1, z - 1) <= y) {
				return true;
			}
			c[9] = true;
			c[15] = true;
		}
		if (c[26] && isAirOrPassable(level, x + 2, y, z)) {
			if (height(level, x + 2, z) <= y) {
				return true;
			}
			c[19] = true;
			c[27] = true;
			c[33] = true;
		}
		if (c[38] && isAirOrPassable(level, x, y, z + 2)) {
			if (height(level, x, z + 2) <= y) {
				return true;
			}
			c[37] = true;
			c[39] = true;
			c[45] = true;
		}
		if (c[22] && isAirOrPassable(level, x - 2, y, z)) {
			if (height(level, x - 2, z) <= y) {
				return true;
			}
			c[15] = true;
			c[21] = true;
			c[29] = true;
		}
		if (c[10] && isAirOrPassable(level, x, y, z - 2)) {
			if (height(level, x, z - 2) <= y) {
				return true;
			}
			c[3] = true;
			c[9] = true;
			c[11] = true;
		}
		if (c[11] && isAirOrPassable(level, x + 1, y, z - 2)) {
			if (height(level, x + 1, z - 2) <= y) {
				return true;
			}
			c[12] = true;
		}
		if (c[19] && isAirOrPassable(level, x + 2, y, z - 1)) {
			if (height(level, x + 2, z - 1) <= y) {
				return true;
			}
			c[12] = true;
		}
		if (c[33] && isAirOrPassable(level, x + 2, y, z + 1)) {
			if (height(level, x + 2, z + 1) <= y) {
				return true;
			}
			c[40] = true;
		}
		if (c[39] && isAirOrPassable(level, x + 1, y, z + 2)) {
			if (height(level, x + 1, z + 2) <= y) {
				return true;
			}
			c[40] = true;
		}
		if (c[37] && isAirOrPassable(level, x - 1, y, z + 2)) {
			if (height(level, x - 1, z + 2) <= y) {
				return true;
			}
			c[36] = true;
		}
		if (c[29] && isAirOrPassable(level, x - 2, y, z + 1)) {
			if (height(level, x - 2, z + 1) <= y) {
				return true;
			}
			c[36] = true;
		}
		if (c[15] && isAirOrPassable(level, x - 2, y, z - 1)) {
			if (height(level, x - 2, z - 1) <= y) {
				return true;
			}
			c[8] = true;
		}
		if (c[9] && isAirOrPassable(level, x - 1, y, z - 2)) {
			if (height(level, x - 1, z - 2) <= y) {
				return true;
			}
			c[8] = true;
		}

		if (c[12] && isAirOrPassable(level, x + 2, y, z - 2) && height(level, x + 2, z - 2) <= y) {
			return true;
		} else if (c[40] && isAirOrPassable(level, x + 2, y, z + 2) && height(level, x + 2, z + 2) <= y) {
			return true;
		} else if (c[36] && isAirOrPassable(level, x - 2, y, z + 2) && height(level, x - 2, z + 2) <= y) {
			return true;
		} else if (c[8] && isAirOrPassable(level, x - 2, y, z - 2) && height(level, x - 2, z - 2) <= y) {
			return true;
		} else if (c[27] && isAirOrPassable(level, x + 3, y, z) && height(level, x + 3, z) <= y) {
			return true;
		} else if (c[45] && isAirOrPassable(level, x, y, z + 3) && height(level, x, z + 3) <= y) {
			return true;
		} else {
			return c[21] && isAirOrPassable(level, x - 3, y, z) && height(level, x - 3, z) <= y
					? true
					: c[3] && isAirOrPassable(level, x, y, z - 3) && height(level, x, z - 3) <= y;
		}
	}

	/**
	 * canonical {@code abw.isAirOrPassableBlock:5537-5549}（端口只实现 {@code include_liquid=false} 口径，
	 * {@code world.isAirOrPassableBlock(x,y,z,false)} 的唯一调用形态；含 3×3 放置门与生成期读取）。
	 */
	public static boolean isAirOrPassableBlock(LevelReader level, int x, int y, int z, boolean includeLiquid) {
		if (includeLiquid) {
			throw new IllegalArgumentException("only include_liquid=false is ported");
		}
		return isAirOrPassable(level, x, y, z);
	}

	/** canonical {@code abw.isAirOrPassableBlock:5537-5549}（{@code include_liquid=false}）。 */
	private static boolean isAirOrPassable(LevelReader level, int x, int y, int z) {
		if (y < 0 || y > 255) {
			return true; // canonical abw:5537-5539：固定边界 y<0||y>255 → true（不用现代 build-height API）
		}
		BlockPos p = new BlockPos(x, y, z);
		if (!level.hasChunkAt(p)) {
			return false; // canonical this.f(x,y,z)：未加载
		}
		BlockState s = level.getBlockState(p);
		if (s.isAir()) {
			return true;
		}
		if (s.liquid()) {
			return false; // include_liquid=false
		}
		return !MiteBlockSolidity.isSolid(s);
	}

	/** canonical {@code abw.l(x,y,z):1350-1352} → {@code adr.d(x,y,z):1313-1315}：本列是否见天
	 * （空区块 false；否则 {@code y >= 高度图 f[]}）—— 与 outdoors 的**降水高度列是两个不同函数**，
	 * 见 {@link MiteAiWorld#canSeeSky}（同一实现点）。
	 */
	public static boolean columnSeesSky(Level level, BlockPos pos) {
		return MiteAiWorld.canSeeSky(level, pos);
	}

	/** canonical {@code abw.h(x,z):2424-2426} = {@code adr.d(x&15,z&15):1592-1595} ⇒
	 * {@code getPrecipitationHeightNew:1551-1589}（{@code MITEConstant.useNewPrecipitationHeightDetermination()}
	 * 恒 true，{@code MITEConstant:73-75}）：自上而下第一个**阻挡降水**方块的 y+1；空区块 0；整列无命中 -1。
	 * 实现点 {@link MiteAiWorld#precipitationHeight(net.minecraft.world.level.LevelReader,int,int)}。
	 */
	static int height(LevelReader level, int x, int z) {
		return MiteAiWorld.precipitationHeight(level, x, z);
	}
}
