package com.mite.content;

import java.util.Random;

/**
 * S1-066 主线01：地下世界（Underworld，原维度 -2）地形核心（canonical {@code ChunkProviderUnderworld}）。
 *
 * <p>忠实移植：`generateNetherTerrain`（噪声场→区块数组；`aqz.G`=水9 / `aqz.y`=石1；var5=32）、
 * `initializeNoiseField`（684.412/2053.236、cos 曲线、var14/var16 端部衰减）、`replaceBlocksForBiome`（`underworld_y_offset!=0`
 * 分支不执行基岩层，仅 offset==0 时才生成；此处按 offset 参数）、`d` 的区块驱动（`hellRNG.setSeed(cx*341873128712L+cz*132897987541L)`）。
 * 噪声组构造顺序含 7 组 + 11 基岩层（保持 Random 消费次序，使 perlin 偏移一致）。
 *
 * <p>不含 `adr` 区块对象、群系装饰（`afp`/`biome.a`）、`acu` 资源装饰与建门/维度（后续链段）。
 */
public final class MiteUnderworldGenerator {
	public static final int STONE = 1;   // aqz.y
	public static final int BEDROCK = 7; // aqz.E
	public static final int WATER = 9;   // aqz.G

	/**
	 * canonical {@code ChunkProviderUnderworld.hellRNG}：**provider 级**共享流。构造时以 world seed 播种
	 * 并被 18 组噪声各消费一次；每个 {@code d()} 按区块坐标重播种（{@code generateChunk}），population
	 * 则不再重播种而直接续用（{@link #currentRandom()}）。因此本类实例必须由 {@code MiteUnderworldChunkGenerator}
	 * 按世界单例持有，不得每块新建后重放。
	 */
	private final Random hellRNG;
	private final MiteNoiseOctaves netherNoiseGen1;
	private final MiteNoiseOctaves netherNoiseGen2;
	private final MiteNoiseOctaves netherNoiseGen3;
	private final MiteNoiseOctaves slowsandGravelNoiseGen;
	private final MiteNoiseOctaves netherrackExclusivityNoiseGen;
	private final MiteNoiseOctaves netherNoiseGen6;
	private final MiteNoiseOctaves netherNoiseGen7;
	@SuppressWarnings("unused")
	private final MiteNoiseOctaves bedrock1a;
	@SuppressWarnings("unused")
	private final MiteNoiseOctaves bedrock1b;
	@SuppressWarnings("unused")
	private final MiteNoiseOctaves bedrock2;
	@SuppressWarnings("unused")
	private final MiteNoiseOctaves bedrock3;
	@SuppressWarnings("unused")
	private final MiteNoiseOctaves bedrock4;
	@SuppressWarnings("unused")
	private final MiteNoiseOctaves bedrock1aBump;
	@SuppressWarnings("unused")
	private final MiteNoiseOctaves bedrock1bBump;
	@SuppressWarnings("unused")
	private final MiteNoiseOctaves bedrock1cBump;
	@SuppressWarnings("unused")
	private final MiteNoiseOctaves bedrock2Bump;
	@SuppressWarnings("unused")
	private final MiteNoiseOctaves bedrock3Bump;
	@SuppressWarnings("unused")
	private final MiteNoiseOctaves bedrock4Bump;

	private double[] noiseField;
	private double[] noiseData1;
	private double[] noiseData2;
	private double[] noiseData3;
	private double[] noiseData4;
	private double[] noiseData5;
	/** canonical {@code aet.placeRandomCobwebs}：使用 world 静态 RNG 表（world seed 初始化）。 */
	private final MiteCobwebPlacer cobweb;
	/** canonical {@code abw.underworld_y_offset}（Underworld = 120）。 */
	private final int yOffset;

	/** canonical {@code WorldInfoShared.getRandomSeedHashed:52-55}：{@code r=new Random(seed); r.nextInt(); return r.nextLong();}。 */
	public static long hashSeed(long rawSeed) {
		Random r = new Random(rawSeed);
		r.nextInt();
		return r.nextLong();
	}

	public MiteUnderworldGenerator(long seed) {
		this(seed, 120, MiteWorldRng.forWorld(seed));
	}

	public MiteUnderworldGenerator(long seed, int yOffset) {
		this(seed, yOffset, MiteWorldRng.forWorld(seed));
	}

	public MiteUnderworldGenerator(long seed, int yOffset, MiteRngTables rng) {
		this.yOffset = yOffset;
		this.hellRNG = new Random(seed);
		this.cobweb = new MiteCobwebPlacer(rng);
		this.netherNoiseGen1 = new MiteNoiseOctaves(this.hellRNG, 16);
		this.netherNoiseGen2 = new MiteNoiseOctaves(this.hellRNG, 16);
		this.netherNoiseGen3 = new MiteNoiseOctaves(this.hellRNG, 8);
		this.slowsandGravelNoiseGen = new MiteNoiseOctaves(this.hellRNG, 4);
		this.netherrackExclusivityNoiseGen = new MiteNoiseOctaves(this.hellRNG, 4);
		this.netherNoiseGen6 = new MiteNoiseOctaves(this.hellRNG, 10);
		this.netherNoiseGen7 = new MiteNoiseOctaves(this.hellRNG, 16);
		this.bedrock1a = new MiteNoiseOctaves(this.hellRNG, 4);
		this.bedrock1b = new MiteNoiseOctaves(this.hellRNG, 4);
		this.bedrock2 = new MiteNoiseOctaves(this.hellRNG, 4);
		this.bedrock3 = new MiteNoiseOctaves(this.hellRNG, 4);
		this.bedrock4 = new MiteNoiseOctaves(this.hellRNG, 4);
		this.bedrock1aBump = new MiteNoiseOctaves(this.hellRNG, 4);
		this.bedrock1bBump = new MiteNoiseOctaves(this.hellRNG, 4);
		this.bedrock1cBump = new MiteNoiseOctaves(this.hellRNG, 4);
		this.bedrock2Bump = new MiteNoiseOctaves(this.hellRNG, 4);
		this.bedrock3Bump = new MiteNoiseOctaves(this.hellRNG, 4);
		this.bedrock4Bump = new MiteNoiseOctaves(this.hellRNG, 4);
	}

	public static final int MANTLE = 95; // aqz.mantleOrCore

	/** canonical {@code adr.getChunkCoordsHash:2144-2148}。 */
	public static int getChunkCoordsHash(int cx, int cz) {
		int hash = 17;
		hash = hash * 31 + cx;
		return hash * 31 + cz;
	}

	/**
	 * canonical {@code adr:144-325} 的 Underworld 层：地形数组(0..127)按 yOffset 上移，下方充地幔/多层基岩，
	 * 输出 256 高的区块数组（索引 {@code (x*16+z)*256+y}）。保留 {@code getMax}/4 环基岩噪声/{@code chance_in_2} 递进索引。
	 * 不含光照 {@code aqz.w} 与 pending blocklight（非地形）。
	 */
	public byte[] applyStrata(int cx, int cz, byte[] terrain128, long hashedSeed, MiteRngTables rng) {
		int baseX = cx * 16;
		int baseZ = cz * 16;
		Random random = new Random(hashedSeed * getChunkCoordsHash(cx, cz));
		int yOffset = this.yOffset;
		double scaleXz = 0.015625;
		double scaleY = 0.03125;
		double[] s1a = this.bedrock1a.sample(null, baseX, 0, baseZ, 16, 1, 16, scaleXz * 2.0, scaleY * 2.0, scaleXz * 2.0);
		double[] s1b = this.bedrock1b.sample(null, baseX, 0, baseZ, 16, 1, 16, scaleXz * 2.0, scaleY * 2.0, scaleXz * 2.0);
		double[] s2 = this.bedrock2.sample(null, baseX, 0, baseZ, 16, 1, 16, scaleXz * 4.0, scaleY * 2.0, scaleXz * 4.0);
		double[] s3 = this.bedrock3.sample(null, baseX, 0, baseZ, 16, 1, 16, scaleXz * 4.0, scaleY * 2.0, scaleXz * 4.0);
		double[] s4 = this.bedrock4.sample(null, baseX, 0, baseZ, 16, 1, 16, scaleXz * 4.0, scaleY * 2.0, scaleXz * 4.0);
		scaleXz = 0.25;
		double[] b1a = this.bedrock1aBump.sample(null, baseX, 0, baseZ, 16, 1, 16, scaleXz * 0.5, scaleY * 2.0, scaleXz * 0.5);
		double[] b1b = this.bedrock1bBump.sample(null, baseX, 0, baseZ, 16, 1, 16, scaleXz * 1.0, scaleY * 2.0, scaleXz * 1.0);
		double[] b1c = this.bedrock1cBump.sample(null, baseX, 0, baseZ, 16, 1, 16, scaleXz * 2.0, scaleY * 2.0, scaleXz * 2.0);
		double[] b2 = this.bedrock2Bump.sample(null, baseX, 0, baseZ, 16, 1, 16, scaleXz * 4.0, scaleY * 2.0, scaleXz * 4.0);
		double[] b3 = this.bedrock3Bump.sample(null, baseX, 0, baseZ, 16, 1, 16, scaleXz * 4.0, scaleY * 2.0, scaleXz * 4.0);
		double[] b4 = this.bedrock4Bump.sample(null, baseX, 0, baseZ, 16, 1, 16, scaleXz * 4.0, scaleY * 2.0, scaleXz * 4.0);
		int rngIndex = cx * 2653 + cz * 6714631;
		byte[] out = new byte[16 * 16 * 256];

		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int numBedrock = yOffset == 0 ? 0 : random.nextInt(3) + 1;
				for (int y = 0 - yOffset; y < (yOffset == 0 ? 128 : 256 - yOffset); y++) {
					byte id;
					if (y >= 0 && y <= 127) {
						int index = (x << 11) | (z << 7) | y;
						id = index >= 0 && index < terrain128.length ? terrain128[index] : (byte) STONE;
						y += yOffset;
					} else {
						y += yOffset;
						if (y < numBedrock) {
							id = (byte) MANTLE;
						} else if (y > 255 - numBedrock) {
							id = (byte) BEDROCK;
						} else {
							id = (byte) STONE;
							int lxzi = z + x * 16;
							double bn = Math.max(s1a[lxzi], s1b[lxzi]);
							int dy = y - 3;
							double bump = b1a[lxzi];
							if (bump > 0.0) {
								bn += bump * 0.25;
							}
							bump = b1b[lxzi];
							if (bump > 0.0) {
								bn += bump * 0.125;
							}
							bump = b1c[lxzi];
							if (bump > 0.0) {
								bn += bump * 0.125;
							}
							bump = b4[lxzi];
							if (bump > 0.0) {
								bn += bump * 0.09375 + 0.125;
							}
							if (bn > 0.0 && dy <= bn * 7.0) {
								id = (byte) BEDROCK;
							}
							if (id != (byte) BEDROCK) {
								dy = y - 32;
								bn = s2[lxzi] - bn * 1.5;
								if (bn > 0.0) {
									if (dy > 0) {
										bump = b2[lxzi];
										if (bump > 0.0) {
											bn += bump * 0.25 + 0.25;
										}
									}
									if (dy < 0) {
										if (rng.chanceIn2[++rngIndex & 32767]) {
											dy++;
										}
										dy = -dy;
									}
									if (dy <= bn * 2.0) {
										id = (byte) BEDROCK;
									}
								}
							}
							if (id != (byte) BEDROCK) {
								dy = y - 72;
								bn = s3[lxzi] - s4[lxzi] * 0.375;
								bn += 0.5;
								if (bn > 0.0) {
									if (dy > 0) {
										bump = b3[lxzi];
										if (bump > 0.0) {
											bn += bump * 0.25 + 0.25;
										}
									}
									if (dy < 0) {
										if (rng.chanceIn2[++rngIndex & 32767]) {
											dy++;
										}
										dy = -dy;
									}
									if (dy <= bn * 2.0) {
										id = (byte) BEDROCK;
									}
								}
							}
							if (id != (byte) BEDROCK) {
								dy = y - 96;
								bn = s4[lxzi] - s3[lxzi] * 0.375;
								bn += 0.5;
								if (bn > 0.0) {
									if (dy > 0) {
										bump = b4[lxzi];
										if (bump > 0.0) {
											bn += bump * 0.25 + 0.25;
										}
									}
									if (dy < 0) {
										if (rng.chanceIn2[++rngIndex & 32767]) {
											dy++;
										}
										dy = -dy;
									}
									if (dy <= bn * 2.0) {
										id = (byte) BEDROCK;
									}
								}
							}
						}
					}
					if (id != 0) {
						out[(x * 16 + z) * 256 + (y & 255)] = id;
					}
					y -= yOffset;
				}
			}
		}
		return out;
	}

	/** canonical {@code ChunkProviderUnderworld.d:156-179}：地形→基岩替换→蛛网（同一 hellRNG 连续消费）。 */
	public void generateChunk(int cx, int cz, byte[] blocks) {
		this.hellRNG.setSeed(cx * 341873128712L + cz * 132897987541L);
		this.generateNetherTerrain(cx, cz, blocks);
		this.replaceBlocksForBiome(blocks);
		this.cobweb.placeRandomCobwebs(blocks, this.hellRNG);
	}

	/**
	 * canonical {@code ChunkProviderUnderworld.i}（{@code :44-64} 的 hellRNG 字段）：provider 拥有的
	 * **同一条**活动流。{@code a:299-314} 的 population 直接续用其当前状态，即最近一次 {@code d()}
	 * 完成地形/表层/蛛网之后的位置（该 {@code d()} 可能是相邻区块触发的），**不**按被装饰区块坐标
	 * 重播种、**不**重放地形。调用方（{@code MiteUnderworldChunkGenerator}）负责保证只在持有该
	 * provider 的监视器时读取它。
	 */
	Random currentRandom() {
		return this.hellRNG;
	}

	/** canonical {@code generateNetherTerrain:67-129}。 */
	public void generateNetherTerrain(int cx, int cz, byte[] blocks) {
		int var4 = 4;
		int var5 = 32;
		int var6 = var4 + 1;
		int var7 = 17;
		int var8 = var4 + 1;
		this.noiseField = this.initializeNoiseField(this.noiseField, cx * var4, 0, cz * var4, var6, var7, var8);

		for (int var9 = 0; var9 < var4; var9++) {
			for (int var10 = 0; var10 < var4; var10++) {
				for (int var11 = 0; var11 < 16; var11++) {
					double var12 = 0.125;
					double var14 = this.noiseField[((var9 + 0) * var8 + var10 + 0) * var7 + var11 + 0];
					double var16 = this.noiseField[((var9 + 0) * var8 + var10 + 1) * var7 + var11 + 0];
					double var18 = this.noiseField[((var9 + 1) * var8 + var10 + 0) * var7 + var11 + 0];
					double var20 = this.noiseField[((var9 + 1) * var8 + var10 + 1) * var7 + var11 + 0];
					double var22 = (this.noiseField[((var9 + 0) * var8 + var10 + 0) * var7 + var11 + 1] - var14) * var12;
					double var24 = (this.noiseField[((var9 + 0) * var8 + var10 + 1) * var7 + var11 + 1] - var16) * var12;
					double var26 = (this.noiseField[((var9 + 1) * var8 + var10 + 0) * var7 + var11 + 1] - var18) * var12;
					double var28 = (this.noiseField[((var9 + 1) * var8 + var10 + 1) * var7 + var11 + 1] - var20) * var12;

					for (int var30 = 0; var30 < 8; var30++) {
						double var31 = 0.25;
						double var33 = var14;
						double var35 = var16;
						double var37 = (var18 - var14) * var31;
						double var39 = (var20 - var16) * var31;

						for (int var41 = 0; var41 < 4; var41++) {
							int var42 = ((var41 + var9 * 4) << 11) | ((var10 * 4) << 7) | (var11 * 8 + var30);
							int var43 = 128;
							double var44 = 0.25;
							double var46 = var33;
							double var48 = (var35 - var33) * var44;

							for (int var50 = 0; var50 < 4; var50++) {
								int var51 = 0;
								if (var11 * 8 + var30 < var5 - 8) {
									var51 = WATER;
								}
								if (var46 > 0.0) {
									var51 = STONE;
								}
								blocks[var42] = (byte) var51;
								var42 += var43;
								var46 += var48;
							}

							var33 += var37;
							var35 += var39;
						}

						var14 += var22;
						var16 += var24;
						var18 += var26;
						var20 += var28;
					}
				}
			}
		}
	}

	/**
	 * canonical {@code replaceBlocksForBiome:131-148}：仅 {@code underworld_y_offset==0} 时生成上下基岩。
	 * Underworld 的 offset=120，故正常路径不在此生成基岩（多层基岩由 {@code adr} 层负责，见后续链段）。
	 */
	public void replaceBlocksForBiome(int yOffset, byte[] blocks) {
		if (yOffset == 0) {
			for (int var7 = 0; var7 < 16; var7++) {
				for (int var8 = 0; var8 < 16; var8++) {
					this.hellRNG.nextDouble();
					this.hellRNG.nextDouble();
					this.hellRNG.nextDouble();
					for (int var15 = 127; var15 >= 0; var15--) {
						int var16 = (var8 * 16 + var7) * 128 + var15;
						if (var15 >= 127 - this.hellRNG.nextInt(5) || var15 <= 0 + this.hellRNG.nextInt(5)) {
							blocks[var16] = (byte) BEDROCK;
						}
					}
				}
			}
		}
	}

	private void replaceBlocksForBiome(byte[] blocks) {
		this.replaceBlocksForBiome(this.yOffset, blocks);
	}

	/** canonical {@code initializeNoiseField:181-285}。 */
	private double[] initializeNoiseField(double[] out, int par2, int par3, int par4, int par5, int par6, int par7) {
		if (out == null) {
			out = new double[par5 * par6 * par7];
		}
		double var8 = 684.412;
		double var10 = 2053.236;
		this.noiseData4 = this.netherNoiseGen6.sample(this.noiseData4, par2, par3, par4, par5, 1, par7, 1.0, 0.0, 1.0);
		this.noiseData5 = this.netherNoiseGen7.sample(this.noiseData5, par2, par3, par4, par5, 1, par7, 100.0, 0.0, 100.0);
		this.noiseData1 = this.netherNoiseGen3.sample(this.noiseData1, par2, par3, par4, par5, par6, par7, var8 / 80.0, var10 / 60.0, var8 / 80.0);
		this.noiseData2 = this.netherNoiseGen1.sample(this.noiseData2, par2, par3, par4, par5, par6, par7, var8, var10, var8);
		this.noiseData3 = this.netherNoiseGen2.sample(this.noiseData3, par2, par3, par4, par5, par6, par7, var8, var10, var8);
		int var12 = 0;
		int var13 = 0;
		double[] var14 = new double[par6];

		for (int var15 = 0; var15 < par6; var15++) {
			var14[var15] = Math.cos(var15 * Math.PI * 6.0 / par6) * 2.0;
			double var16 = var15;
			if (var15 > par6 / 2) {
				var16 = par6 - 1 - var15;
			}
			if (var16 < 4.0) {
				var16 = 4.0 - var16;
				var14[var15] -= var16 * var16 * var16 * 10.0;
			}
		}

		for (int var361 = 0; var361 < par5; var361++) {
			for (int var36x = 0; var36x < par7; var36x++) {
				double var17 = (this.noiseData4[var13] + 256.0) / 512.0;
				if (var17 > 1.0) {
					var17 = 1.0;
				}
				double var19 = 0.0;
				double var21 = this.noiseData5[var13] / 8000.0;
				if (var21 < 0.0) {
					var21 = -var21;
				}
				var21 = var21 * 3.0 - 3.0;
				if (var21 < 0.0) {
					var21 /= 2.0;
					if (var21 < -1.0) {
						var21 = -1.0;
					}
					var21 /= 1.4;
					var21 /= 2.0;
					var17 = 0.0;
				} else {
					if (var21 > 1.0) {
						var21 = 1.0;
					}
					var21 /= 6.0;
				}
				var17 += 0.5;
				var21 = var21 * par6 / 16.0;
				var13++;

				for (int var23 = 0; var23 < par6; var23++) {
					double var24 = 0.0;
					double var26 = var14[var23];
					double var28 = this.noiseData2[var12] / 512.0;
					double var30 = this.noiseData3[var12] / 512.0;
					double var32 = (this.noiseData1[var12] / 10.0 + 1.0) / 2.0;
					if (var32 < 0.0) {
						var24 = var28;
					} else if (var32 > 1.0) {
						var24 = var30;
					} else {
						var24 = var28 + (var30 - var28) * var32;
					}
					var24 -= var26;
					if (var23 > par6 - 4) {
						double var34 = (var23 - (par6 - 4)) / 3.0F;
						var24 = var24 * (1.0 - var34) + -10.0 * var34;
					}
					if (var23 < var19) {
						double var34 = (var19 - var23) / 4.0;
						if (var34 < 0.0) {
							var34 = 0.0;
						}
						if (var34 > 1.0) {
							var34 = 1.0;
						}
						var24 = var24 * (1.0 - var34) + -10.0 * var34;
					}
					out[var12] = var24;
					var12++;
				}
			}
		}
		return out;
	}
}
