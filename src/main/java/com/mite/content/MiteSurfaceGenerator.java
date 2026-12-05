package com.mite.content;

import java.util.Random;

/**
 * S1-066 地表（canonical {@code aet.a(cx,cz,byte[],acq[]):177-267}）+ 其噪声前置（构造 {@code aet:38-49}）。
 *
 * <p>构造噪声组严格按 canonical 顺序 16/16/8/4/10/16/8/4 消费同一 {@link Random}（{@link #getRandom()} 供后续蛛网核继续使用）。
 * 输入显式 256 列 canonical 顶层/填充字节与温度，**不猜现代群系映射**。
 *
 * <p>数值边界原样保留：{@code earliest>=165} 防麻点、{@code >=168} 改进石暴露、水位 {@code 63}、
 * 冻结比较 {@code <0.15F}（注意与湖的 {@code <=0.15F} 不同）、三组 stone noise、{@code nextInt(5)} 基岩、
 * 砂→砂岩 {@code nextInt(4)}；{@code var9+var8*16} 群系列序与 {@code local_xz_index=var8+var9*16} 及块索引 {@code (var9*16+var8)*128+var16} 全部保留。
 */
public final class MiteSurfaceGenerator {
	public static final int STONE = 1;        // aqz.y
	public static final int GRASS = 2;        // aqz.z
	public static final int DIRT = 3;         // aqz.A
	public static final int BEDROCK = 7;      // aqz.E
	public static final int WATER_STILL = 9;  // aqz.G
	public static final int SAND = 12;        // aqz.J
	public static final int SANDSTONE = 24;   // aqz.V
	public static final int ICE = 79;         // aqz.aY

	private final Random k;
	private final MiteNoiseOctaves l;
	private final MiteNoiseOctaves m;
	private final MiteNoiseOctaves n;
	private final MiteNoiseOctaves o;
	private final MiteNoiseOctaves a;
	private final MiteNoiseOctaves b;
	private final MiteNoiseOctaves c;
	private final MiteNoiseOctaves noiseGen8;

	private double[] s = new double[256];
	private double[] stoneNoise2 = new double[256];
	private double[] stoneNoise3 = new double[256];

	// 基础地形/密度场（canonical aet:52-111 + 323-436）
	private float[] iWeights = null;
	private double[] g;
	private double[] h;
	private double[] d;
	private double[] e;
	private double[] f;
	private double[] r;
	/** canonical aet:59 请求的 10×10 粗群系窗口（显式输入 acq.D/E），索引 [x + z*10]。 */
	private final float[] coarseDepth = new float[100];
	private final float[] coarseScale = new float[100];

	/** canonical {@code aet:38-49}（噪声组顺序与 Random 消费）。 */
	public MiteSurfaceGenerator(long seed) {
		this.k = new Random(seed);
		this.l = new MiteNoiseOctaves(this.k, 16);
		this.m = new MiteNoiseOctaves(this.k, 16);
		this.n = new MiteNoiseOctaves(this.k, 8);
		this.o = new MiteNoiseOctaves(this.k, 4);
		this.a = new MiteNoiseOctaves(this.k, 10);
		this.b = new MiteNoiseOctaves(this.k, 16);
		this.c = new MiteNoiseOctaves(this.k, 8);
		this.noiseGen8 = new MiteNoiseOctaves(this.k, 4);
	}

	/** 供蛛网核等继续消费同一 Random。 */
	public Random getRandom() {
		return this.k;
	}

	/** canonical {@code aet:283}：区块入口播种一次（之后地形→地表→蛛网共用此 Random，不重播种）。 */
	public void beginChunk(int par1, int par2) {
		this.k.setSeed(par1 * 341873128712L + par2 * 132897987541L);
	}

	/** 显式输入 canonical aet:59 的 10×10 粗群系窗口（acq.D/E），索引 [x + z*10]。 */
	public void setCoarseBiomes(float[] depth, float[] scale) {
		System.arraycopy(depth, 0, this.coarseDepth, 0, 100);
		System.arraycopy(scale, 0, this.coarseScale, 0, 100);
	}

	/** canonical {@code aet.a(double[],...):323-436} 密度场（5×17×5，含 10×10 粗群系插值）。 */
	private double[] computeDensity(double[] out, int par2, int par3, int par4, int par5, int par6, int par7) {
		if (out == null) {
			out = new double[par5 * par6 * par7];
		}

		if (this.iWeights == null) {
			this.iWeights = new float[25];

			for (int var8 = -2; var8 <= 2; var8++) {
				for (int var9 = -2; var9 <= 2; var9++) {
					// canonical ls.c(float) = (float)Math.sqrt(float)
					float var10 = 10.0F / (float) Math.sqrt(var8 * var8 + var9 * var9 + 0.2F);
					this.iWeights[var8 + 2 + (var9 + 2) * 5] = var10;
				}
			}
		}

		double var44 = 684.412;
		double var45 = 684.412;
		this.g = this.a.sample(this.g, par2, par4, par5, par7, 1.121, 1.121, 0.5);
		this.h = this.b.sample(this.h, par2, par4, par5, par7, 200.0, 200.0, 0.5);
		this.d = this.n.sample(this.d, par2, par3, par4, par5, par6, par7, var44 / 80.0, var45 / 160.0, var44 / 80.0);
		this.e = this.l.sample(this.e, par2, par3, par4, par5, par6, par7, var44, var45, var44);
		this.f = this.m.sample(this.f, par2, par3, par4, par5, par6, par7, var44, var45, var44);
		int var12 = 0;
		int var13 = 0;

		for (int var14 = 0; var14 < par5; var14++) {
			for (int var15 = 0; var15 < par7; var15++) {
				float var16 = 0.0F;
				float var17 = 0.0F;
				float var18 = 0.0F;
				int var19 = 2;
				float var20D = this.coarseDepth[(var14 + 2) + (var15 + 2) * (par5 + 5)];

				for (int var21 = -var19; var21 <= var19; var21++) {
					for (int var22 = -var19; var22 <= var19; var22++) {
						int ci = (var14 + var21 + 2) + (var15 + var22 + 2) * (par5 + 5);
						float bD = this.coarseDepth[ci];
						float bE = this.coarseScale[ci];
						float var24 = this.iWeights[var21 + 2 + (var22 + 2) * 5] / (bD + 2.0F);

						if (bD > var20D) {
							var24 /= 2.0F;
						}

						var16 += bE * var24;
						var17 += bD * var24;
						var18 += var24;
					}
				}

				var16 /= var18;
				var17 /= var18;
				var16 = var16 * 0.9F + 0.1F;
				var17 = (var17 * 4.0F - 1.0F) / 8.0F;
				double var47 = this.h[var13] / 8000.0;

				if (var47 < 0.0) {
					var47 = -var47 * 0.3;
				}

				var47 = var47 * 3.0 - 2.0;

				if (var47 < 0.0) {
					var47 /= 2.0;

					if (var47 < -1.0) {
						var47 = -1.0;
					}

					var47 /= 1.4;
					var47 /= 2.0;
				} else {
					if (var47 > 1.0) {
						var47 = 1.0;
					}

					var47 /= 8.0;
				}

				var13++;

				for (int var46 = 0; var46 < par6; var46++) {
					double var48 = var17;
					double var26 = var16;
					var48 += var47 * 0.2;
					var48 = var48 * par6 / 16.0;
					double var28 = par6 / 2.0 + var48 * 4.0;
					double var30 = 0.0;
					double var32 = (var46 - var28) * 12.0 * 128.0 / 128.0 / var26;

					if (var32 < 0.0) {
						var32 *= 4.0;
					}

					double var34 = this.e[var12] / 512.0;
					double var36 = this.f[var12] / 512.0;
					double var38 = (this.d[var12] / 10.0 + 1.0) / 2.0;

					if (var38 < 0.0) {
						var30 = var34;
					} else if (var38 > 1.0) {
						var30 = var36;
					} else {
						var30 = var34 + (var36 - var34) * var38;
					}

					var30 -= var32;

					if (var46 > par6 - 4) {
						double var40 = (var46 - (par6 - 4)) / 3.0F;
						var30 = var30 * (1.0 - var40) + -10.0 * var40;
					}

					out[var12] = var30;
					var12++;
				}
			}
		}

		return out;
	}

	/** canonical {@code aet.a(int,int,byte[]):52-111} 基础地形（使用 {@link #setCoarseBiomes} 的 10×10 粗群系）。 */
	public void generateTerrain(int par1, int par2, byte[] par3ArrayOfByte) {
		int var4 = 4;
		int var5 = 16;
		int var6 = 63;
		int var7 = var4 + 1;
		int var8 = 17;
		int var9 = var4 + 1;
		this.r = this.computeDensity(this.r, par1 * var4, 0, par2 * var4, var7, var8, var9);

		for (int var10 = 0; var10 < var4; var10++) {
			for (int var11 = 0; var11 < var4; var11++) {
				for (int var12 = 0; var12 < var5; var12++) {
					double var13 = 0.125;
					double var15 = this.r[((var10 + 0) * var9 + var11 + 0) * var8 + var12 + 0];
					double var17 = this.r[((var10 + 0) * var9 + var11 + 1) * var8 + var12 + 0];
					double var19 = this.r[((var10 + 1) * var9 + var11 + 0) * var8 + var12 + 0];
					double var21 = this.r[((var10 + 1) * var9 + var11 + 1) * var8 + var12 + 0];
					double var23 = (this.r[((var10 + 0) * var9 + var11 + 0) * var8 + var12 + 1] - var15) * var13;
					double var25 = (this.r[((var10 + 0) * var9 + var11 + 1) * var8 + var12 + 1] - var17) * var13;
					double var27 = (this.r[((var10 + 1) * var9 + var11 + 0) * var8 + var12 + 1] - var19) * var13;
					double var29 = (this.r[((var10 + 1) * var9 + var11 + 1) * var8 + var12 + 1] - var21) * var13;

					for (int var31 = 0; var31 < 8; var31++) {
						double var32 = 0.25;
						double var34 = var15;
						double var36 = var17;
						double var38 = (var19 - var15) * var32;
						double var40 = (var21 - var17) * var32;

						for (int var42 = 0; var42 < 4; var42++) {
							int var43 = (var42 + var10 * 4) << 11 | (0 + var11 * 4) << 7 | (var12 * 8 + var31);
							int var44 = 128;
							var43 -= var44;
							double var45 = 0.25;
							double var49 = (var36 - var34) * var45;
							double var47 = var34 - var49;

							for (int var51 = 0; var51 < 4; var51++) {
								if ((var47 += var49) > 0.0) {
									par3ArrayOfByte[var43 += var44] = (byte) STONE;
								} else if (var12 * 8 + var31 < var6) {
									par3ArrayOfByte[var43 += var44] = (byte) WATER_STILL;
								} else {
									par3ArrayOfByte[var43 += var44] = 0;
								}
							}

							var34 += var38;
							var36 += var40;
						}

						var15 += var23;
						var17 += var25;
						var19 += var27;
						var21 += var29;
					}
				}
			}
		}
	}

	/**
	 * 区块入口（canonical {@code aet.a(int,int):283-287}）：{@code beginChunk} 播种一次 → 基础地形 → 地表；
	 * 之后 {@link #getRandom()} 可继续交蛛网（不重播种）。
	 */
	public void generateChunk(int cx, int cz, byte[] blocks, float[] coarseDepth, float[] coarseScale,
			byte[] fineTop, byte[] fineFiller, float[] fineTemp, int earliest) {
		this.beginChunk(cx, cz);
		this.setCoarseBiomes(coarseDepth, coarseScale);
		this.generateTerrain(cx, cz, blocks);
		this.apply(cx, cz, blocks, fineTop, fineFiller, fineTemp, earliest);
	}

	/**
	 * canonical {@code aet.a:177-267}。
	 *
	 * @param par1 chunkX；@param par2 chunkZ；@param par3 目标 16×16×128 byte 数组（就地改写）
	 * @param top 256 列顶层方块字节（{@code acq.A}）；@param filler 256 列填充字节（{@code acq.B}）；@param temperature 256 列温度（{@code acq.j()}）
	 * @param earliest {@code world.x.getEarliestMITEReleaseRunIn()}（本段不猜，由调用者显式给出）
	 */
	public void apply(int par1, int par2, byte[] par3, byte[] top, byte[] filler, float[] temperature, int earliest) {
		boolean preventPockmarking = earliest >= 165;
		boolean useImprovedStoneExposing = earliest >= 168;
		int var5 = 63;
		double var6 = 0.03125;

		if (useImprovedStoneExposing) {
			this.s = this.o.sample(this.s, par1 * 16, 0, par2 * 16, 16, 1, 16, var6 * 2.0, var6 * 2.0, var6 * 2.0);
			this.stoneNoise2 = this.o.sample(this.stoneNoise2, par1 * 16, 0, par2 * 16, 16, 1, 16, var6 * 16.0, var6 * 16.0, var6 * 16.0);
			this.stoneNoise3 = this.noiseGen8.sample(this.stoneNoise3, par1 * 16, 0, par2 * 16, 16, 1, 16, var6 * 32.0, var6 * 32.0, var6 * 32.0);
		} else {
			this.s = this.o.sample(this.s, par1 * 16, par2 * 16, 0, 16, 16, 1, var6 * 2.0, var6 * 2.0, var6 * 2.0);
		}

		for (int var8 = 0; var8 < 16; var8++) {
			for (int var9 = 0; var9 < 16; var9++) {
				int col = var9 + var8 * 16;
				float var11 = temperature[col];
				int localXzIndex = var8 + var9 * 16;
				double var12Double;

				if (useImprovedStoneExposing) {
					var12Double = this.s[localXzIndex] / 3.0 + 3.0 - 0.5;
				} else {
					var12Double = this.s[localXzIndex] / 3.0 + 3.0 + this.k.nextDouble() * 0.25;
				}

				int var12 = (int) var12Double;
				int var13 = -1;
				byte var14 = top[col];
				byte var15 = filler[col];
				int threshold = useImprovedStoneExposing ? (int) (this.stoneNoise2[localXzIndex] / 3.0 + 1.0) : 0;

				for (int var16 = 127; var16 >= 0; var16--) {
					int var17 = (var9 * 16 + var8) * 128 + var16;

					if (var16 <= 0 + this.k.nextInt(5)) {
						par3[var17] = (byte) BEDROCK;
					} else {
						byte var18 = par3[var17];

						if (var18 == 0) {
							var13 = -1;
						} else if (var18 == STONE) {
							if (var13 == -1) {
								boolean aboveWaterTable = var16 >= var5;

								if (var12 > 0) {
									if (var16 >= var5 - 4 && var16 <= var5 + 1) {
										var14 = top[col];
										var15 = filler[col];
									}
								} else {
									if (useImprovedStoneExposing) {
										var14 = var12Double < 0.25 ? 0 : (threshold <= 0 && aboveWaterTable ? top[col] : 0);

										if (var14 == 0 && aboveWaterTable && var12Double > 0.7) {
											if (var12Double > 0.95) {
												var14 = top[col];
											} else if (this.stoneNoise3[localXzIndex] < 1.0) {
												var14 = (byte) STONE;
											}
										}
									} else {
										var14 = preventPockmarking ? top[col] : 0;
									}

									var15 = (byte) STONE;
								}

								if (!aboveWaterTable && var14 == 0) {
									if (var11 < 0.15F) {
										var14 = (byte) ICE;
									} else {
										var14 = (byte) WATER_STILL;
									}
								}

								var13 = var12;

								if (var16 >= var5 - 1) {
									// Only submerged grass surfaces become dirt; exposed low shores retain grass.
									int cover = var16 < 127 ? par3[var17 + 1] & 255 : 0;
									par3[var17] = var14 == GRASS && (cover == 8 || cover == WATER_STILL || cover == ICE)
											? (byte) DIRT : var14;
								} else {
									par3[var17] = var15;
								}
							} else if (var13 > 0) {
								var13--;
								par3[var17] = var15;

								if (var13 == 0 && var15 == SAND) {
									var13 = this.k.nextInt(4);
									var15 = (byte) SANDSTONE;
								}
							}
						}
					}
				}
			}
		}
	}
}
