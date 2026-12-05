package com.mite.content;

import java.util.Arrays;
import java.util.Random;

/**
 * S1-066 地表地形多倍频噪声（canonical {@code ajt}，忠实移植）。
 *
 * <p>构造：{@code new MiteNoiseOctaves(rand, octaves)} → 创建 octaves 个 {@link MiteNoisePerlin}（顺序/消费与 canonical 一致）。
 * {@code a(...)}（canonical ajt.a:16-44）保留 {@code ls.d} 取整、{@code %16777216L}、{@code var27/=2.0} 与 8/10 参重载。
 */
public final class MiteNoiseOctaves {
	private final MiteNoisePerlin[] gens;
	private final int octaves;

	public MiteNoiseOctaves(Random rand, int octaves) {
		this.octaves = octaves;
		this.gens = new MiteNoisePerlin[octaves];

		for (int i = 0; i < octaves; i++) {
			this.gens[i] = new MiteNoisePerlin(rand);
		}
	}

	private static long floorLong(double v) {
		long l = (long) v;
		return v < l ? l - 1L : l; // canonical ls.d(double)
	}

	/** canonical {@code ajt.a:16-44}。 */
	public double[] sample(double[] out, int par2, int par3, int par4, int par5, int par6, int par7,
			double par8, double par10, double par12) {
		if (out == null) {
			out = new double[par5 * par6 * par7];
		} else {
			Arrays.fill(out, 0.0);
		}

		double var27 = 1.0;

		for (int var16 = 0; var16 < this.octaves; var16++) {
			double var17 = par2 * var27 * par8;
			double var19 = par3 * var27 * par10;
			double var21 = par4 * var27 * par12;
			long var23 = floorLong(var17);
			long var25 = floorLong(var21);
			var17 -= var23;
			var21 -= var25;
			var23 %= 16777216L;
			var25 %= 16777216L;
			var17 += var23;
			var21 += var25;
			this.gens[var16].populate(out, var17, var19, var21, par5, par6, par7,
					par8 * var27, par10 * var27, par12 * var27, var27);
			var27 /= 2.0;
		}

		return out;
	}

	/** canonical {@code ajt.a:46-48}。 */
	public double[] sample(double[] out, int par2, int par3, int par4, int par5, double par6, double par8, double par10) {
		return this.sample(out, par2, 10, par3, par4, 1, par5, par6, 1.0, par8);
	}
}
