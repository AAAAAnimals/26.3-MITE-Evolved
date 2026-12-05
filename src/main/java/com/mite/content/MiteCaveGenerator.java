package com.mite.content;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * S1-066 主世界洞穴生成**忠实算法核心**（canonical {@code aer} 来源区块随机调度 + {@code aeq.a:331-384} 实际覆写 + {@code aeq.a:16-282} 洞室递归）。
 *
 * <p>纯算法、无游戏类依赖：通过 {@link World} 读群系/顶层方块并输出砂后处理；目标写入 **16×16×128 byte 数组**（{@code (x*16+z)*128+y}），
 * **不跨区块写**，故不依赖 COORD-005/006。**使用实际被调用的覆写 {@code a:331-384}，不移植未被调用的 {@code xrecursiveGenerate:284-329}。**
 *
 * <p>canonical 依据：{@code aer:9-27}（world seed 取两 nextLong、来源区块 ±8 双循环、乘法异或播种、{@code random_number_index}）；
 * {@code aeq.a:331-384}（频率 0.8/1.2/1.4/1.0、{@code nextInt((int)(15.0F/frequency))}、三重 {@code nextInt(30)}、
 * {@code earliestRelease>=166} 大型隧道加频 23<y<33 rarity2、15<y<41 次级放大）；{@code aeq.a:16-282}（ls 查表、水拒绝、
 * {@code y<10} 熔岩、草下泥土变顶层方块、{@code pending_sand_falls} 输出）；{@code ls.java}（sin/cos 65536 查表与 floor）。
 */
public final class MiteCaveGenerator {
	// canonical 方块 id（aqz）
	public static final int GRASS_BLOCK = 2;      // aqz.z
	public static final int STONE = 1;            // aqz.y
	public static final int DIRT = 3;             // aqz.A
	public static final int WATER_MOVING = 8;     // aqz.F
	public static final int WATER_STILL = 9;      // aqz.G
	public static final int LAVA_MOVING = 10;     // aqz.H
	public static final int SAND = 12;            // aqz.J
	public static final int SANDSTONE = 24;       // aqz.V
	public static final int COBWEB = 30;          // aqz.ab (aet:588 block_id_web)

	private static final int SOURCE_RADIUS = 8;

	/** canonical {@code acq} 频率相关群系分类（c=Plains/h=Swampland/o=IceMountains/e=ExtremeHills）。 */
	public enum BiomeCat { PLAINS, SWAMPLAND, ICE_MOUNTAINS, EXTREME_HILLS, OTHER }

	/** 洞穴/世界访问抽象（现代接入层实现）。 */
	public interface World {
		/** {@code abw.H()} = 世界种子。 */
		long levelSeed();

		/** 群系分类（用于频率 0.8/1.2/1.4/1.0）。 */
		BiomeCat biomeCategory(int blockX, int blockZ);

		/** 群系顶层方块 id（{@code acq.A}：草/菌丝）。 */
		int biomeTopBlockId(int blockX, int blockZ);

		/** {@code world.x.getEarliestMITEReleaseRunIn()}。 */
		int earliestRelease();

		/** 砂后处理输出契约：把 {@code pending_sand_falls} 条目（xz_index → y）交回世界（不得静默丢失）。 */
		void addPendingSandFall(int xzIndex, int y);
	}

	// ls 三角查表
	private static final float[] SIN = new float[65536];

	static {
		for (int i = 0; i < 65536; i++) {
			SIN[i] = (float) Math.sin(i * Math.PI * 2.0 / 65536.0);
		}
	}

	private static float lsA(float f) {
		return SIN[(int) (f * 10430.378F) & 65535];
	}

	private static float lsB(float f) {
		return SIN[(int) (f * 10430.378F + 16384.0F) & 65535];
	}

	/** {@code ls.c(double)} = 向下取整。 */
	private static int lsFloor(double d) {
		int v = (int) d;
		return d < v ? v - 1 : v;
	}

	private final World world;
	private final Random random = new Random();
	private final Map<Integer, Integer> pendingSandFalls = new HashMap<>();

	public MiteCaveGenerator(World world) {
		this.world = world;
	}

	/** canonical {@code aer.a:9-27}：以目标区块为中心，来源区块 ±8 双循环，各以乘法异或播种后生成。 */
	public void generate(int targetChunkX, int targetChunkZ, byte[] blocks) {
		long seed = this.world.levelSeed();
		this.random.setSeed(seed);
		long r1 = this.random.nextLong();
		long r2 = this.random.nextLong();

		for (int sx = targetChunkX - SOURCE_RADIUS; sx <= targetChunkX + SOURCE_RADIUS; sx++) {
			for (int sz = targetChunkZ - SOURCE_RADIUS; sz <= targetChunkZ + SOURCE_RADIUS; sz++) {
				long v13 = sx * r1;
				long v15 = sz * r2;
				this.random.setSeed(v13 ^ v15 ^ seed);
				this.randomNumberIndex = (int) (v13 ^ v15 ^ seed) & 32767;
				this.generateSource(targetChunkX, targetChunkZ, sx, sz, blocks);
			}
		}
	}

	/** canonical {@code aeq.a:331-384}（实际覆写，非 xrecursiveGenerate）。 */
	private void generateSource(int tchunkX, int tchunkZ, int sx, int sz, byte[] blocks) {
		BiomeCat cat = this.world.biomeCategory(sx * 16, sz * 16);
		float frequency;

		if (cat == BiomeCat.PLAINS || cat == BiomeCat.SWAMPLAND) {
			frequency = 0.8F;
		} else if (cat == BiomeCat.ICE_MOUNTAINS) {
			frequency = 1.2F;
		} else if (cat == BiomeCat.EXTREME_HILLS) {
			frequency = 1.4F;
		} else {
			frequency = 1.0F;
		}

		if (this.random.nextInt((int) (15.0F / frequency)) == 0) {
			int count = this.random.nextInt(this.random.nextInt(this.random.nextInt(30) + 1) + 1);
			count = (int) (count * frequency);
			boolean increaseLarge = this.world.earliestRelease() >= 166;

			for (int i = 0; i < count; i++) {
				double x = sx * 16 + this.random.nextInt(16);
				double y = this.random.nextInt(this.random.nextInt(120) + 8);
				double z = sz * 16 + this.random.nextInt(16);
				int branches = 1;
				int rarity;

				if (!increaseLarge) {
					rarity = 10;
				} else {
					rarity = y > 23.0 && y < 33.0 ? 2 : 10;
				}

				if (this.random.nextInt(4) == 0) {
					this.carveDefault(this.random.nextLong(), tchunkX, tchunkZ, blocks, x, y, z);
					branches += this.random.nextInt(4);
				}

				for (int j = 0; j < branches; j++) {
					float yaw = this.random.nextFloat() * (float) Math.PI * 2.0F;
					float pitch = (this.random.nextFloat() - 0.5F) * 2.0F / 8.0F;
					float size = this.random.nextFloat() * 2.0F + this.random.nextFloat();

					if (this.random.nextInt(rarity) == 0) {
						size *= this.random.nextFloat() * this.random.nextFloat() * 3.0F + 1.0F;
						if (rarity < 10) {
							size *= 1.0F + this.random.nextFloat() * 0.5F;
						}
					} else if (increaseLarge && y < 41.0 && y > 15.0 && this.random.nextInt(2) == 0) {
						size *= this.random.nextFloat() * this.random.nextFloat() * 1.5F + 1.0F;
					}

					this.carveTunnel(this.random.nextLong(), tchunkX, tchunkZ, blocks, x, y, z, size, yaw, pitch, 0, 0, 1.0);
				}
			}
		}
	}

	/** canonical {@code aeq.a:16-18}（默认大小隧道入口）。 */
	private void carveDefault(long seed, int tchunkX, int tchunkZ, byte[] blocks, double x, double y, double z) {
		this.carveTunnel(seed, tchunkX, tchunkZ, blocks, x, y, z, 1.0F + this.random.nextFloat() * 6.0F, 0.0F, 0.0F, -1, -1, 0.5);
	}

	/** canonical {@code aeq.a:20-282} 洞室递归（逐式保留）。 */
	private void carveTunnel(long seed, int tchunkX, int tchunkZ, byte[] blocks, double x, double y, double z,
			float size, float yawArg, float pitchArg, int step, int maxStep, double heightMod) {
		int tX16 = tchunkX * 16;
		int tZ16 = tchunkZ * 16;
		double centerX = tX16 + 8;
		double centerZ = tZ16 + 8;
		float driftA = 0.0F;
		float driftB = 0.0F;
		Random local = new Random(seed);

		if (maxStep <= 0) {
			int r = SOURCE_RADIUS * 16 - 16;
			maxStep = r - local.nextInt(r / 4);
		}

		boolean isStart = false;

		if (step == -1) {
			step = maxStep / 2;
			isStart = true;
		}

		int branchAt = local.nextInt(maxStep / 2) + maxStep / 4;
		boolean straighten = local.nextInt(6) == 0;
		java.util.HashMap<Integer, Integer> sandTmp = new java.util.HashMap<>();

		while (step < maxStep) {
			double radiusXZ = 1.5 + lsA(step * (float) Math.PI / maxStep) * size * 1.0F;
			double radiusY = radiusXZ * heightMod;
			float cosPitch = lsB(pitchArg);
			float sinPitch = lsA(pitchArg);
			x += lsB(yawArg) * cosPitch;
			y += sinPitch;
			z += lsA(yawArg) * cosPitch;

			if (straighten) {
				pitchArg *= 0.92F;
			} else {
				pitchArg *= 0.7F;
			}

			pitchArg += driftB * 0.1F;
			yawArg += driftA * 0.1F;
			driftB *= 0.9F;
			driftA *= 0.75F;
			driftB += (local.nextFloat() - local.nextFloat()) * local.nextFloat() * 2.0F;
			driftA += (local.nextFloat() - local.nextFloat()) * local.nextFloat() * 4.0F;

			if (!isStart && step == branchAt && size > 1.0F && maxStep > 0) {
				this.carveTunnel(local.nextLong(), tchunkX, tchunkZ, blocks, x, y, z,
						local.nextFloat() * 0.5F + 0.5F, yawArg - (float) (Math.PI / 2), pitchArg / 3.0F, step, maxStep, 1.0);
				this.carveTunnel(local.nextLong(), tchunkX, tchunkZ, blocks, x, y, z,
						local.nextFloat() * 0.5F + 0.5F, yawArg + (float) (Math.PI / 2), pitchArg / 3.0F, step, maxStep, 1.0);
				return;
			}

			if (isStart || local.nextInt(4) != 0) {
				double dx = x - centerX;
				double dz = z - centerZ;
				double remaining = maxStep - step;
				double reach = size + 2.0F + 16.0F;

				if (dx * dx + dz * dz - remaining * remaining > reach * reach) {
					return;
				}

				if (x >= centerX - 16.0 - radiusXZ * 2.0 && z >= centerZ - 16.0 - radiusXZ * 2.0
						&& x <= centerX + 16.0 + radiusXZ * 2.0 && z <= centerZ + 16.0 + radiusXZ * 2.0) {
					int x0 = lsFloor(x - radiusXZ) - tX16 - 1;
					int x1 = lsFloor(x + radiusXZ) - tX16 + 1;
					int y0 = lsFloor(y - radiusY) - 1;
					int y1 = lsFloor(y + radiusY) + 1;
					int z0 = lsFloor(z - radiusXZ) - tZ16 - 1;
					int z1 = lsFloor(z + radiusXZ) - tZ16 + 1;

					if (x0 < 0) {
						x0 = 0;
					}

					if (x1 > 16) {
						x1 = 16;
					}

					if (y0 < 1) {
						y0 = 1;
					}

					if (y1 > 120) {
						y1 = 120;
					}

					if (z0 < 0) {
						z0 = 0;
					}

					if (z1 > 16) {
						z1 = 16;
					}

					boolean water = false;

					for (int a = x0; !water && a < x1; a++) {
						int a16 = a * 16;

						for (int b = z0; !water && b < z1; b++) {
							int base = (a16 + b) * 128;

							for (int c = y1 + 1; !water && c >= y0 - 1; c--) {
								int idx = base + c;
								if (c >= 0 && c < 128) {
									if (blocks[idx] == WATER_MOVING || blocks[idx] == WATER_STILL) {
										water = true;
									}

									if (c != y0 - 1 && a != x0 && a != x1 - 1 && b != z0 && b != z1 - 1) {
										c = y0;
									}
								}
							}
						}
					}

					if (!water) {
						sandTmp.clear();

						for (int a = x0; a < x1; a++) {
							double nx = (a + tX16 + 0.5 - x) / radiusXZ;

							for (int b = z0; b < z1; b++) {
								int topBlockId = this.world.biomeTopBlockId(a + tX16, b + tZ16);
								double nz = (b + tZ16 + 0.5 - z) / radiusXZ;
								int idx = (a * 16 + b) * 128 + y1;
								boolean seenGrass = false;

								if (nx * nx + nz * nz < 1.0) {
									for (int c = y1 - 1; c >= y0; c--) {
										double ny = (c + 0.5 - y) / radiusY;

										if (ny > -0.7 && nx * nx + ny * ny + nz * nz < 1.0) {
											byte block = blocks[idx];

											if (block == GRASS_BLOCK) {
												seenGrass = true;
											}

											if (block == STONE || block == DIRT || block == GRASS_BLOCK
													|| block == SAND || block == SANDSTONE) {
												if (c < 10) {
													blocks[idx] = (byte) LAVA_MOVING;
												} else {
													int above = idx + 1;
													int aboveId = blocks[above];

													if (aboveId == SAND) {
														boolean abort = false;
														byte v;

														do {
															v = blocks[++above];

															if (v == WATER_STILL) {
																abort = true;
																break;
															}
														} while (v == SAND);

														if (abort) {
															c = 0;
															idx--;
															continue;
														}
													}

													if (block != SAND) {
														blocks[idx] = 0;
													}

													if (seenGrass && blocks[idx - 1] == DIRT) {
														blocks[idx - 1] = (byte) topBlockId;
													} else if (blocks[idx + 1] == SAND) {
														int xzIndex = a + b * 16;

														if (!sandTmp.containsKey(xzIndex)) {
															sandTmp.put(xzIndex, c + 2);
														}
													}
												}
											}
										}

										idx--;
									}
								}
							}
						}

						if (!sandTmp.isEmpty()) {
							for (Map.Entry<Integer, Integer> entry : sandTmp.entrySet()) {
								int xzIndex = entry.getKey();
								int c = entry.getValue();
								int localX = xzIndex % 16;
								int localZ = xzIndex / 16;
								int idx;

								for (idx = (localX * 16 + localZ) * 128 + c;
									c > 48 && (blocks[idx] != SAND || blocks[idx - 1] != 0);
									c--) {
									idx--;
								}

								if (blocks[idx] == SAND) {
									this.world.addPendingSandFall(xzIndex, c);
								}
							}

							sandTmp.clear();
						}

						if (isStart) {
							break;
						}
					}
				}
			}

			step++;
		}
	}

	private int randomNumberIndex; // canonical aer.random_number_index（保留字段语义）

	/**
	 * canonical {@code aet.performSandFalls:586-623} 的**无游戏依赖砂柱执行器**（纯数组，逐式保留）。
	 *
	 * <p>调度契约：由**调用者**在结构生成之后、且 {@code world.x.getEarliestMITEReleaseRunIn() >= 189} 时调用；
	 * **不得**放入 {@link #generate} 末尾提前执行。canonical {@code aet} 真实链为
	 * {@code aeq(洞穴)→aem(峡谷)→cave_network(>=139)→placeRandomCobwebs→结构→砂(>=189)}；**矿脉属更后的装饰段**（不是 aet:289 的 aem）。
	 * {@code earliest<189} 时 pending 应交由区块持久化接口（现代接入未完成）。
	 *
	 * <p>索引语义：{@code xz_index = local_x + local_z*16}；{@code index_at_y0 = (local_x<<11)|(local_z<<7) = (local_x*16+local_z)*128}；
	 * 蛛网({@code aqz.ab=30})与空气视为可穿透，连续砂柱整体下落，落定后上段清空（不足部分置 0）。
	 *
	 * @param pendingSandFalls 由 {@link World#addPendingSandFall(int,int)} 收集的砂后处理表（xz_index → y）
	 * @param blockIds 目标 16×16×128 区块数组
	 */
	public static void performSandFalls(Map<Integer, Integer> pendingSandFalls, byte[] blockIds) {
		final byte sandId = (byte) SAND;   // aqz.J
		final byte webId = (byte) COBWEB;  // aqz.ab

		for (Map.Entry<Integer, Integer> entry : pendingSandFalls.entrySet()) {
			int xzIndex = entry.getKey();
			int y = entry.getValue();
			int localX = xzIndex % 16;
			int localZ = xzIndex / 16;
			int indexAtY0 = localX << 11 | localZ << 7;
			int index = indexAtY0 | y;

			if (blockIds[index] == sandId) {
				int numSandBlocks = 1;

				while (blockIds[++index] == sandId) {
					numSandBlocks++;
				}

				int maxY = y + numSandBlocks - 1;

				while (true) {
					int blockId = blockIds[indexAtY0 + y - 1];

					if (blockId != 0 && blockId != webId) {
						y--;

						while (++y <= maxY) {
							int idx = indexAtY0 + y;
							numSandBlocks--;
							blockIds[idx] = (byte) (numSandBlocks < 0 ? 0 : SAND);
						}

						break;
					}

					y--;
				}
			}
		}
	}
}
