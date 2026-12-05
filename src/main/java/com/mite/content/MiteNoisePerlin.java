package com.mite.content;

import java.util.Random;

/**
 * S1-066 地表地形噪声原始块（canonical {@code ajs}，忠实移植）。
 *
 * <p>含置换表构造（3 次 nextDouble + Fisher-Yates nextInt(256-i)）、2D/3D 梯度、以及把噪声采样写入数组的
 * {@code a(...)}（canonical ajs.a:50-167，含 {@code par9==1} 与 else 两支）。索引/取整/插值顺序原样保留。
 */
public final class MiteNoisePerlin {
	private final int[] d = new int[512];
	public double a;
	public double b;
	public double c;

	public MiteNoisePerlin(Random rand) {
		this.a = rand.nextDouble() * 256.0;
		this.b = rand.nextDouble() * 256.0;
		this.c = rand.nextDouble() * 256.0;
		int var2 = 0;

		while (var2 < 256) {
			this.d[var2] = var2++;
		}

		for (int var5 = 0; var5 < 256; var5++) {
			int var3 = rand.nextInt(256 - var5) + var5;
			int var4 = this.d[var5];
			this.d[var5] = this.d[var3];
			this.d[var3] = var4;
			this.d[var5 + 256] = this.d[var5];
		}
	}

	private double lerp(double t, double v0, double v1) {
		return v0 + t * (v1 - v0); // canonical ajs.b(par1,par3,par5)
	}

	private double grad2(int hash, double x, double y) {
		int h = hash & 15;
		double u = (1 - ((h & 8) >> 3)) * x;
		double v = h < 4 ? 0.0 : (h != 12 && h != 14 ? y : x);
		return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
	}

	private double grad3(int hash, double x, double y, double z) {
		int h = hash & 15;
		double u = h < 8 ? x : y;
		double v = h < 4 ? y : (h != 12 && h != 14 ? z : x);
		return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
	}

	private static double floor(double v) {
		int i = (int) v;
		return v < i ? i - 1 : i;
	}

	/** canonical {@code ajs.a:50-167}。 */
	public void populate(double[] out, double par2, double par4, double par6, int par8, int par9, int par10,
			double par11, double par13, double par15, double par17) {
		if (par9 == 1) {
			double var72 = 0.0;
			double var71 = 0.0;
			int var77 = 0;
			double var74 = 1.0 / par17;

			for (int var30 = 0; var30 < par8; var30++) {
				double var31 = par2 + var30 * par11 + this.a;
				int var78 = (int) var31;

				if (var31 < var78) {
					var78--;
				}

				int var34 = var78 & 0xFF;
				var31 -= var78;
				double var35 = var31 * var31 * var31 * (var31 * (var31 * 6.0 - 15.0) + 10.0);

				for (int var37 = 0; var37 < par10; var37++) {
					double var38 = par6 + var37 * par15 + this.c;
					int var40 = (int) var38;

					if (var38 < var40) {
						var40--;
					}

					int var41 = var40 & 0xFF;
					var38 -= var40;
					double var42 = var38 * var38 * var38 * (var38 * (var38 * 6.0 - 15.0) + 10.0);
					int var19 = this.d[var34] + 0;
					int var64 = this.d[var19] + var41;
					int var69 = this.d[var34 + 1] + 0;
					int var22 = this.d[var69] + var41;
					var72 = this.lerp(var35, this.grad2(this.d[var64], var31, var38), this.grad3(this.d[var22], var31 - 1.0, 0.0, var38));
					var71 = this.lerp(var35, this.grad3(this.d[var64 + 1], var31, 0.0, var38 - 1.0), this.grad3(this.d[var22 + 1], var31 - 1.0, 0.0, var38 - 1.0));
					double var79 = this.lerp(var42, var72, var71);
					out[var77++] += var79 * var74;
				}
			}
		} else {
			int var19 = 0;
			double var20 = 1.0 / par17;
			int var22 = -1;
			double var29 = 0.0;
			double var31 = 0.0;
			double var33 = 0.0;
			double var35 = 0.0;
			// 性能：y 方向的取整/小数/fade 只依赖 var51，与 x、z 无关 ⇒ 每次调用预算一次（表达式与原逐点计算完全相同，结果逐位一致）。
			int[] yIdx = new int[par9];
			double[] yFrac = new double[par9];
			double[] yFade = new double[par9];

			for (int var51 = 0; var51 < par9; var51++) {
				double var52 = par4 + var51 * par13 + this.b;
				int var54 = (int) var52;

				if (var52 < var54) {
					var54--;
				}

				var52 -= var54;
				yIdx[var51] = var54 & 0xFF;
				yFrac[var51] = var52;
				yFade[var51] = var52 * var52 * var52 * (var52 * (var52 * 6.0 - 15.0) + 10.0);
			}

			for (int var37 = 0; var37 < par8; var37++) {
				double var38 = par2 + var37 * par11 + this.a;
				int var40 = (int) var38;

				if (var38 < var40) {
					var40--;
				}

				int var41 = var40 & 0xFF;
				var38 -= var40;
				double var42 = var38 * var38 * var38 * (var38 * (var38 * 6.0 - 15.0) + 10.0);

				for (int var44 = 0; var44 < par10; var44++) {
					double var45 = par6 + var44 * par15 + this.c;
					int var47 = (int) var45;

					if (var45 < var47) {
						var47--;
					}

					int var48 = var47 & 0xFF;
					var45 -= var47;
					double var49 = var45 * var45 * var45 * (var45 * (var45 * 6.0 - 15.0) + 10.0);

					for (int var51 = 0; var51 < par9; var51++) {
						int var55 = yIdx[var51];
						double var52 = yFrac[var51];
						double var56 = yFade[var51];

						if (var51 == 0 || var55 != var22) {
							var22 = var55;
							int var68 = this.d[var41] + var55;
							int var73 = this.d[var68] + var48;
							int var70 = this.d[var68 + 1] + var48;
							int var76 = this.d[var41 + 1] + var55;
							int var77 = this.d[var76] + var48;
							int var75 = this.d[var76 + 1] + var48;
							var29 = this.lerp(var42, this.grad3(this.d[var73], var38, var52, var45), this.grad3(this.d[var77], var38 - 1.0, var52, var45));
							var31 = this.lerp(var42, this.grad3(this.d[var70], var38, var52 - 1.0, var45), this.grad3(this.d[var75], var38 - 1.0, var52 - 1.0, var45));
							var33 = this.lerp(var42, this.grad3(this.d[var73 + 1], var38, var52, var45 - 1.0), this.grad3(this.d[var77 + 1], var38 - 1.0, var52, var45 - 1.0));
							var35 = this.lerp(var42, this.grad3(this.d[var70 + 1], var38, var52 - 1.0, var45 - 1.0), this.grad3(this.d[var75 + 1], var38 - 1.0, var52 - 1.0, var45 - 1.0));
						}

						double var58 = this.lerp(var56, var29, var31);
						double var60 = this.lerp(var56, var33, var35);
						double var62 = this.lerp(var49, var58, var60);
						out[var19++] += var62 * var20;
					}
				}
			}
		}
	}
}
