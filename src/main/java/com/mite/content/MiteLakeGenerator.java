package com.mite.content;

import java.util.Random;

/**
 * S1-063 主世界水/熔岩湖**忠实算法核心**（canonical {@code afm} 湖体 + {@code aet.a:451-497} 湖泊循环）。
 *
 * <p>纯算法、无游戏类依赖：通过 {@link World} 读写。方块以 canonical 数字 id 表达（{@link #WATER} 等）。
 *
 * <p><b>canonical 依据</b>：
 * <ul>
 *   <li>{@code aet.a(ado,int,int):451-497}：种子初始化后结构生成返回 {@code var11}（村庄）抑制湖泊；
 *       4 次尝试，每次 {@code !var11 && k.nextInt(6)==0}；{@code x/z = base + k.nextInt(16)+8}、
 *       {@code y = k.nextInt(128)}；{@code j=1..i} 且 {@code y>16} 时 {@code y=k.nextInt(y)} 重抽；
 *       {@code Math.random()*32.0 >= y-16} 分支内 {@code k.nextInt(20)==0} 取水否则熔岩，另一分支
 *       沙漠/沙漠丘陵跳过否则水。**{@code Math.random()} 与区块 {@code k} 分离，不得替换。**</li>
 *   <li>{@code afm.a:11-223}：{@code x/z 先减 8}；下探拒绝 {@code y<=4}；16×16×8 布尔体；
 *       {@code nextInt(4)+4} 个椭球，每球 6 个 {@code nextDouble}、{@code 4..7} 层 double 运算与原循环顺序；
 *       边界液体/实体检查、树干/树叶/木板保护、挖空/填液、上方非法块清理至 255、泥土→草/菌丝、
 *       熔岩石壳、冻结/雪与竖直树干补齐。</li>
 * </ul>
 *
 * <p><b>本核心与接入层的已知适配/前置（如实，不冒称等价）</b>：
 * 上游结构随机消费未复现（{@code aet.a:461-466} 的 {@code w/v/u/x} 结构生成先消费 {@code k}，
 * {@code var11} 由村庄生成返回）；{@code isLegalOn} 已保留显式液体/null 支撑，未映射方块仍近似；
 * 二维群系/光照以现代 3D 语义近似；{@code Math.random} 行为保留。详见 S1-063 报告。
 */
public final class MiteLakeGenerator {
	// canonical aqz 数字 id（仅本算法用到的身份）
	public static final int AIR = 0;
	public static final int STONE = 1;      // aqz.y
	public static final int GRASS = 2;      // aqz.z
	public static final int DIRT = 3;       // aqz.A
	public static final int PLANKS = 5;     // aqz.C
	public static final int WATER = 9;      // aqz.G（water_still）
	public static final int LAVA = 11;      // aqz.I（lava_still）
	public static final int LOG = 17;       // aqz.O
	public static final int LEAVES = 18;    // aqz.P
	public static final int SNOW = 78;      // aqz.aX（雪层）
	public static final int ICE = 79;       // aqz.aY
	public static final int MYCELIUM = 110; // aqz.bD

	/** 湖体/世界访问抽象（现代接入层实现；返回 canonical 数字 id）。 */
	public interface World {
		/** {@code abw.a(x,y,z)} 读方块 id（0=air）。 */
		int getBlockId(int x, int y, int z);

		/** {@code abw.h(x,y,z)} metadata。 */
		int getMetadata(int x, int y, int z);

		/** {@code abw.f(x,y,z,id,meta,2)} 写入（flag 2）。 */
		void setBlock(int x, int y, int z, int blockId, int meta);

		/** {@code abw.c(x,y,z)} = 方块 id 为 0（air）。 */
		boolean isAir(int x, int y, int z);

		/** {@code abw.g(x,y,z).a()} = 材质 isSolid。 */
		boolean isSolidMaterial(int x, int y, int z);

		/** {@code abw.g(x,y,z).d()} = 材质 isLiquid。 */
		boolean isLiquidMaterial(int x, int y, int z);

		/** {@code abw.isAirOrPassableBlock(x,y,z,include_liquid)}。 */
		boolean isAirOrPassable(int x, int y, int z, boolean includeLiquid);

		/** {@code abw.b(ach.a,x,y,z)} = 天光值（0..15）。 */
		int getSkylight(int x, int y, int z);

		/** {@code abw.h(x,z)} = 每列高度图（canonical 最高不透明块 y + 1，见 S1-062）。 */
		int getHeight(int x, int z);

		/** {@code biome.isFreezing()}。 */
		boolean isFreezing(int x, int z);

		/** {@code abw.isBlockTopFlatAndSolid(x,y,z)}。 */
		boolean isBlockTopFlatAndSolid(int x, int y, int z);

		/** afm:123/129: explicit lake liquid first, then null support (AIR). */
		boolean isLegalOn(int x, int y, int z, int supportId);

		/** 群系顶层方块 id（{@code acq.<biome>.A}：菌丝 aqz.bD / 草 aqz.z）。 */
		int getBiomeTopBlockId(int x, int z);

		/** 该位置是否为轴向上的原木（{@code arj.getAxis(metadata).isUpDown()}）。 */
		boolean isLogAxisUpDown(int x, int y, int z);

		/** 该位置群系是否为沙漠/沙漠丘陵（{@code acq.d}/{@code acq.s}）。 */
		boolean isDesertBiome(int x, int z);
	}

	/**
	 * canonical {@code aet.a:468-497} 湖泊循环。{@code k} 为该区块 Random（连续消费）。
	 *
	 * @param villageSuppressed canonical {@code var11}（村庄抑制）；上游结构随机消费未复现，见类注释
	 * @param mathRandom        注入的 {@code Math.random()} 供体（保持与区块 {@code k} 分离，便于确定性测试）
	 * @return 实际生成的湖数
	 */
	public static int generateLakes(World world, Random k, int baseX, int baseZ, boolean villageSuppressed,
			java.util.function.DoubleSupplier mathRandom) {
		boolean desert = world.isDesertBiome(baseX + 16, baseZ + 16); // aet:455 var6
		int lakes = 0;

		for (int i = 0; i < 4; i++) {
			if (!villageSuppressed && k.nextInt(6) == 0) {
				int x = baseX + k.nextInt(16) + 8;
				int y = k.nextInt(128);
				int z = baseZ + k.nextInt(16) + 8;

				for (int j = 1; j < i; j++) {
					if (y > 16) {
						y = k.nextInt(y);
					}
				}

				int liquid;

				if (mathRandom.getAsDouble() * 32.0 >= y - 16) {
					liquid = k.nextInt(20) == 0 ? WATER : LAVA;
				} else {
					if (desert) {
						continue;
					}

					liquid = WATER;
				}

				if (new MiteLakeGenerator(liquid).generate(world, k, x, y, z)) {
					lakes++;
				}
			}
		}

		return lakes;
	}

	private final int liquidId;

	private MiteLakeGenerator(int liquidId) {
		this.liquidId = liquidId;
	}

	/** canonical {@code afm:64} 上边界：{@code c>=4 && material.isLiquid()} → 拒绝（不豁免任何液体）。 */
	public static boolean rejectsUpperBoundary(boolean liquidMaterial) {
		return liquidMaterial;
	}

	/** canonical {@code afm:68} 下边界：{@code c<4 && !material.isSolid() && blockId != this.a} → 拒绝
	 * （仅豁免**当前湖液体** {@code lakeLiquidId}；异液亦拒绝）。**实体时 {@code &&} 短路，不取 blockId**。 */
	public static boolean rejectsLowerBoundary(boolean solidMaterial, java.util.function.IntSupplier blockId,
			int lakeLiquidId) {
		return !solidMaterial && blockId.getAsInt() != lakeLiquidId;
	}

	/** canonical {@code afm.a:11-223}。 */
	private boolean generate(World world, Random r, int x, int y, int z) {
		x -= 8;
		z -= 8;

		while (y > 5 && world.isAir(x, y, z)) {
			y--;
		}

		if (y <= 4) {
			return false;
		}

		y -= 4;
		boolean[] mask = new boolean[2048];
		int ellipsoids = r.nextInt(4) + 4;

		for (int n = 0; n < ellipsoids; n++) {
			double d1 = r.nextDouble() * 6.0 + 3.0;
			double d2 = r.nextDouble() * 4.0 + 2.0;
			double d3 = r.nextDouble() * 6.0 + 3.0;
			double c1 = r.nextDouble() * (16.0 - d1 - 2.0) + 1.0 + d1 / 2.0;
			double c2 = r.nextDouble() * (8.0 - d2 - 4.0) + 2.0 + d2 / 2.0;
			double c3 = r.nextDouble() * (16.0 - d3 - 2.0) + 1.0 + d3 / 2.0;

			for (int a = 1; a < 15; a++) {
				for (int b = 1; b < 15; b++) {
					for (int c = 1; c < 7; c++) {
						double e = (a - c1) / (d1 / 2.0);
						double f = (c - c2) / (d2 / 2.0);
						double g = (b - c3) / (d3 / 2.0);

						if (e * e + f * f + g * g < 1.0) {
							mask[(a * 16 + b) * 8 + c] = true;
						}
					}
				}
			}
		}

		// 边界液体/实体检查（afm:50-74）
		for (int a = 0; a < 16; a++) {
			for (int b = 0; b < 16; b++) {
				for (int c = 0; c < 8; c++) {
					boolean edge = !mask[(a * 16 + b) * 8 + c]
							&& (a < 15 && mask[((a + 1) * 16 + b) * 8 + c]
								|| a > 0 && mask[((a - 1) * 16 + b) * 8 + c]
								|| b < 15 && mask[(a * 16 + b + 1) * 8 + c]
								|| b > 0 && mask[(a * 16 + (b - 1)) * 8 + c]
								|| c < 7 && mask[(a * 16 + b) * 8 + c + 1]
								|| c > 0 && mask[(a * 16 + b) * 8 + (c - 1)]);

					if (edge) {
						if (c >= 4) {
							if (rejectsUpperBoundary(world.isLiquidMaterial(x + a, y + c, z + b))) {
								return false;
							}
						} else {
							final int fx = x + a;
							final int fy = y + c;
							final int fz = z + b;

							if (rejectsLowerBoundary(world.isSolidMaterial(fx, fy, fz),
									() -> world.getBlockId(fx, fy, fz), this.liquidId)) {
								return false;
							}
						}
					}
				}
			}
		}

		// 树木保护（afm:76-103）
		for (int a = 0; a < 16; a++) {
			for (int b = 0; b < 16; b++) {
				for (int c = 0; c < 8; c++) {
					if (!mask[(a * 16 + b) * 8 + c]) {
						continue;
					}

					if (c < 3) {
						if (world.getBlockId(x + a, y + c + 1, z + b) == LOG) {
							return false;
						}
					} else if (c >= 4) {
						int above = world.getBlockId(x + a, y + c, z + b);

						if (above == LOG || above == LEAVES || above == PLANKS) {
							mask[(a * 16 + b) * 8 + c] = false;
						}
					} else {
						if (world.getBlockId(x + a, y + c + 1, z + b) == LOG) {
							mask[(a * 16 + b) * 8 + c] = false;
						}
					}
				}
			}
		}

		// 挖空/填液 + 上方非法块清理（afm:107-139）
		for (int a = 0; a < 16; a++) {
			for (int b = 0; b < 16; b++) {
				for (int c = 0; c < 8; c++) {
					if (!mask[(a * 16 + b) * 8 + c]) {
						continue;
					}

					int cellX = x + a;
					int cellY = y + c;
					int cellZ = z + b;
					world.setBlock(cellX, cellY, cellZ, c >= 4 ? AIR : this.liquidId, 0);

					int aboveId = world.getBlockId(cellX, cellY + 1, cellZ);

					if (aboveId != AIR && !world.isLegalOn(cellX, cellY + 1, cellZ, this.liquidId)) {
						world.setBlock(cellX, cellY + 1, cellZ, AIR, 0);
						int ya = cellY + 1;

						while (++ya < 256) {
							int id = world.getBlockId(cellX, ya, cellZ);

							if (id == AIR || world.isLegalOn(cellX, ya, cellZ, AIR)) {
								break;
							}

							world.setBlock(cellX, ya, cellZ, AIR, 0);
						}
					}
				}
			}
		}

		// 泥土→草/菌丝（afm:141-156）
		for (int a = 0; a < 16; a++) {
			for (int b = 0; b < 16; b++) {
				for (int c = 4; c < 8; c++) {
					if (mask[(a * 16 + b) * 8 + c]
							&& world.getBlockId(x + a, y + c - 1, z + b) == DIRT
							&& world.getSkylight(x + a, y + c, z + b) > 0) {
						if (world.getBiomeTopBlockId(x + a, z + b) == MYCELIUM) {
							world.setBlock(x + a, y + c - 1, z + b, MYCELIUM, 0);
						} else {
							world.setBlock(x + a, y + c - 1, z + b, GRASS, 0);
						}
					}
				}
			}
		}

		// 熔岩石壳（afm:158-177）
		if (this.liquidId == LAVA) {
			for (int a = 0; a < 16; a++) {
				for (int b = 0; b < 16; b++) {
					for (int c = 0; c < 8; c++) {
						boolean edge = !mask[(a * 16 + b) * 8 + c]
								&& (a < 15 && mask[((a + 1) * 16 + b) * 8 + c]
									|| a > 0 && mask[((a - 1) * 16 + b) * 8 + c]
									|| b < 15 && mask[(a * 16 + b + 1) * 8 + c]
									|| b > 0 && mask[(a * 16 + (b - 1)) * 8 + c]
									|| c < 7 && mask[(a * 16 + b) * 8 + c + 1]
									|| c > 0 && mask[(a * 16 + b) * 8 + (c - 1)]);

						if (edge && (c < 4 || r.nextInt(2) != 0)
								&& world.isSolidMaterial(x + a, y + c, z + b)) {
							world.setBlock(x + a, y + c, z + b, STONE, 0);
						}
					}
				}
			}
		}

		// 冻结/雪/草顶 + 竖直树干补齐（afm:179-220）
		for (int a = 0; a < 16; a++) {
			for (int b = 0; b < 16; b++) {
				int px = x + a;
				int pz = z + b;

				if (world.isFreezing(px, pz)) {
					int ty = world.getHeight(px, pz) - 1;
					int top = world.getBlockId(px, ty, pz);

					if (top == WATER) {
						world.setBlock(px, ty, pz, ICE, 0);
					} else if (top != ICE && world.isBlockTopFlatAndSolid(px, ty, pz)
							&& world.isAir(px, ty + 1, pz)) {
						world.setBlock(px, ty + 1, pz, SNOW, 0);
					}

					for (int dy = 7; dy >= 0; dy--) {
						int yy = y + dy;

						if (world.getBlockId(px, yy, pz) == WATER && world.isAir(px, yy + 1, pz)) {
							world.setBlock(px, yy, pz, ICE, 0);
						}
					}
				} else {
					int ty = world.getHeight(px, pz) - 1;

					if (world.getBlockId(px, ty, pz) == DIRT) {
						world.setBlock(px, ty, pz, GRASS, 0);
					}
				}

				for (int dy = 7; dy >= 0; dy--) {
					int yy = y + dy;

					if (world.isAirOrPassable(px, yy, pz, true)
							&& world.getBlockId(px, yy + 1, pz) == LOG
							&& world.isLogAxisUpDown(px, yy + 1, pz)) {
						world.setBlock(px, yy, pz, LOG, world.getMetadata(px, yy + 1, pz));
					}
				}
			}
		}

		return true;
	}
}
