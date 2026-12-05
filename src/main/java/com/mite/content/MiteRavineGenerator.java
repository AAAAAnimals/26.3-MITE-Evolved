package com.mite.content;

import java.util.Random;

/**
 * S1-066 主世界峡谷生成**忠实算法核心**（canonical {@code aet.y = aem}，属同一地下洞穴完整链的下一段）。
 *
 * <p>纯算法、无游戏类依赖；目标写入 16×16×128 byte 数组（{@code (x*16+z)*128+y}），不跨区块写。
 *
 * <p>canonical 依据：
 * <ul>
 *   <li>{@code aer:9-27} 来源调度（world seed 两 nextLong、±8 双循环、乘法异或播种）；aer:10/19 的
 *       {@code isGenAllowedInChunk} 门（目标与每个来源都判）；</li>
 *   <li>{@code aem:212-213} {@code isGenAllowedInBiome = biome != acq.b}（**排除 Ocean**）；</li>
 *   <li>{@code aem:190-206} 来源触发：{@code earliest>=139 ? nextInt(100) : nextInt(50)}，{@code worldSeed==1 && 来源(-6,31)} 强制生成
 *       （**nextInt 仍先被消耗**，{@code ||} 右侧 force）；{@code y=nextInt(nextInt(40)+8)+20}；size/局部种子原顺序；</li>
 *   <li>{@code aem:14-187} 完整宽度表 d[1024]（原仅填 0..127）/轨迹/边界水拒绝/底层熔岩/草下 top 回填；
 *       几何 {@code (nx²+nz²)*d[var49] + ny²/6.0 < 1}（**峡谷特有**）；</li>
 *   <li>{@code aem:162-168} **峡谷砂处理不同于洞穴**：直接清掉被挖块上方连续砂柱，**不输出砂 pending**，保留原 if/else 顺序。</li>
 * </ul>
 */
public final class MiteRavineGenerator {
	// canonical 方块 id（aqz）
	public static final int GRASS_BLOCK = 2;
	public static final int STONE = 1;
	public static final int DIRT = 3;
	public static final int WATER_MOVING = 8;
	public static final int WATER_STILL = 9;
	public static final int LAVA_MOVING = 10;
	public static final int SAND = 12;
	public static final int SANDSTONE = 24;

	private static final int SOURCE_RADIUS = 8;

	/** 峡谷/世界访问抽象（现代接入层实现；本批不接生产）。 */
	public interface World {
		/** {@code abw.H()} = 世界种子。 */
		long levelSeed();

		/** canonical {@code aer:10/19 + aem:212-213}：该列群系是否**允许**生成（{@code biome != acq.b(Ocean)}）。 */
		boolean isGenerationAllowed(int blockX, int blockZ);

		/** 群系顶层方块 id（{@code acq.A}）。 */
		int biomeTopBlockId(int blockX, int blockZ);

		/** {@code world.x.getEarliestMITEReleaseRunIn()}。 */
		int earliestRelease();
	}

	// ls 三角查表（与 ls.java 一致）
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
	/** 来源 RNG。非 final：允许有界定向测试注入受控 Random（行为不变），不扩大生产 API。 */
	private Random random = new Random();
	private int randomNumberIndex;

	public MiteRavineGenerator(World world) {
		this.world = world;
	}

	/** canonical {@code aer.a:9-27}（含目标/来源 Ocean 资格门）。 */
	public void generate(int targetChunkX, int targetChunkZ, byte[] blocks) {
		if (!this.world.isGenerationAllowed(targetChunkX * 16, targetChunkZ * 16)) {
			return; // aer:10 目标资格门
		}

		long seed = this.world.levelSeed();
		this.random.setSeed(seed);
		long r1 = this.random.nextLong();
		long r2 = this.random.nextLong();

		for (int sx = targetChunkX - SOURCE_RADIUS; sx <= targetChunkX + SOURCE_RADIUS; sx++) {
			for (int sz = targetChunkZ - SOURCE_RADIUS; sz <= targetChunkZ + SOURCE_RADIUS; sz++) {
				if (!this.world.isGenerationAllowed(sx * 16, sz * 16)) {
					continue; // aer:19 来源资格门
				}

				long v13 = sx * r1;
				long v15 = sz * r2;
				this.random.setSeed(v13 ^ v15 ^ seed);
				this.randomNumberIndex = (int) (v13 ^ v15 ^ seed) & 32767;
				this.generateSource(targetChunkX, targetChunkZ, sx, sz, blocks);
			}
		}
	}

	/** canonical {@code aem:190-206}。 */
	private void generateSource(int tchunkX, int tchunkZ, int sx, int sz, byte[] blocks) {
		boolean forceGeneration = this.world.levelSeed() == 1L && sx == -6 && sz == 31;
		int bound = this.world.earliestRelease() >= 139 ? 100 : 50;

		// 注意：|| 左侧先求值 -> 即使 force 成立，nextInt(bound) 仍被消耗（canonical 顺序）。
		if (this.random.nextInt(bound) == 0 || forceGeneration) {
			double x = sx * 16 + this.random.nextInt(16);
			double y = this.random.nextInt(this.random.nextInt(40) + 8) + 20;
			double z = sz * 16 + this.random.nextInt(16);
			int count = 1; // aem:200 byte var13 = 1

			for (int i = 0; i < count; i++) {
				float yaw = this.random.nextFloat() * (float) Math.PI * 2.0F;
				float pitch = (this.random.nextFloat() - 0.5F) * 2.0F / 8.0F;
				float size = (this.random.nextFloat() * 2.0F + this.random.nextFloat()) * 2.0F;
				this.carveTunnel(this.random.nextLong(), tchunkX, tchunkZ, blocks, x, y, z, size, yaw, pitch, 0, 0, 3.0);
			}
		}
	}

	/** canonical {@code aem:14-187} 峡谷递归/轨迹与挖空（逐式保留）。 */
	private void carveTunnel(long seed, int tchunkX, int tchunkZ, byte[] blocks, double x, double y, double z,
			float size, float yawArg, float pitchArg, int step, int maxStep, double heightMod) {
		Random local = new Random(seed);
		double centerX = tchunkX * 16 + 8;
		double centerZ = tchunkZ * 16 + 8;
		float driftYaw = 0.0F;   // var24
		float driftPitch = 0.0F; // var25

		if (maxStep <= 0) {
			int v = SOURCE_RADIUS * 16 - 16;
			maxStep = v - local.nextInt(v / 4);
		}

		boolean isStart = false;

		if (step == -1) {
			step = maxStep / 2;
			isStart = true;
		}

		float width = 1.0F; // var27
		float[] d = new float[1024];

		for (int i = 0; i < 128; i++) { // canonical 仅填 0..127
			if (i == 0 || local.nextInt(3) == 0) {
				width = 1.0F + local.nextFloat() * local.nextFloat() * 1.0F;
			}

			d[i] = width * width;
		}

		for (; step < maxStep; step++) {
			double radiusXZ = 1.5 + lsA(step * (float) Math.PI / maxStep) * size * 1.0F;
			double radiusY = radiusXZ * heightMod;
			radiusXZ *= local.nextFloat() * 0.25 + 0.75;
			radiusY *= local.nextFloat() * 0.25 + 0.75;
			float cosPitch = lsB(pitchArg);
			float sinPitch = lsA(pitchArg);
			x += lsB(yawArg) * cosPitch;
			y += sinPitch;
			z += lsA(yawArg) * cosPitch;
			pitchArg *= 0.7F;
			pitchArg += driftPitch * 0.05F;
			yawArg += driftYaw * 0.05F;
			driftPitch *= 0.8F;
			driftYaw *= 0.5F;
			driftPitch += (local.nextFloat() - local.nextFloat()) * local.nextFloat() * 2.0F;
			driftYaw += (local.nextFloat() - local.nextFloat()) * local.nextFloat() * 4.0F;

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
					int x0 = lsFloor(x - radiusXZ) - tchunkX * 16 - 1;
					int x1 = lsFloor(x + radiusXZ) - tchunkX * 16 + 1;
					int y0 = lsFloor(y - radiusY) - 1;
					int y1 = lsFloor(y + radiusY) + 1;
					int z0 = lsFloor(z - radiusXZ) - tchunkZ * 16 - 1;
					int z1 = lsFloor(z + radiusXZ) - tchunkZ * 16 + 1;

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
						for (int b = z0; !water && b < z1; b++) {
							for (int c = y1 + 1; !water && c >= y0 - 1; c--) {
								int idx = (a * 16 + b) * 128 + c;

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
						for (int a = x0; a < x1; a++) {
							double nx = (a + tchunkX * 16 + 0.5 - x) / radiusXZ;

							for (int b = z0; b < z1; b++) {
								double nz = (b + tchunkZ * 16 + 0.5 - z) / radiusXZ;
								int idx = (a * 16 + b) * 128 + y1;
								boolean seenGrass = false;

								if (nx * nx + nz * nz < 1.0) {
									for (int c = y1 - 1; c >= y0; c--) {
										double ny = (c + 0.5 - y) / radiusY;

										if ((nx * nx + nz * nz) * d[c] + ny * ny / 6.0 < 1.0) {
											byte block = blocks[idx];

											if (block == GRASS_BLOCK) {
												seenGrass = true;
											}

											if (block == STONE || block == DIRT || block == GRASS_BLOCK
													|| block == SAND || block == SANDSTONE) {
												if (c < 10) {
													blocks[idx] = (byte) LAVA_MOVING;
												} else {
													blocks[idx] = 0;

													if (seenGrass && blocks[idx - 1] == DIRT) {
														blocks[idx - 1] = (byte) this.world.biomeTopBlockId(a + tchunkX * 16, b + tchunkZ * 16);
													} else if (blocks[idx + 1] == SAND) {
														int index = idx + 1;
														blocks[index] = 0;

														while (blocks[++index] == SAND) {
															blocks[index] = 0;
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

						if (isStart) {
							break;
						}
					}
				}
			}
		}
	}
}
