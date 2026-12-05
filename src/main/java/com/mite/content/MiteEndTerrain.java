package com.mite.content;

import java.util.Random;

/** aeu构造/地形/密度；末地仅中心岛，无现代外岛/城/紫颂。原ls.c(float)是sqrt(float)。 */
public final class MiteEndTerrain {
	private final MiteNoiseOctaves low, high, blend, scale, depth;
	public MiteEndTerrain(long seed) {
		Random random = new Random(seed);
		low = new MiteNoiseOctaves(random, 16);
		high = new MiteNoiseOctaves(random, 16);
		blend = new MiteNoiseOctaves(random, 8);
		scale = new MiteNoiseOctaves(random, 10);
		depth = new MiteNoiseOctaves(random, 16);
	}
	public byte[] generate(int cx, int cz) {
		byte[] blocks = new byte[32768];
		double[] field = density(cx * 2, cz * 2);
		for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) for (int y = 0; y < 32; y++) {
			double a = field[(x * 3 + z) * 33 + y], b = field[(x * 3 + z + 1) * 33 + y];
			double c = field[((x + 1) * 3 + z) * 33 + y], d = field[((x + 1) * 3 + z + 1) * 33 + y];
			double da = (field[(x * 3 + z) * 33 + y + 1] - a) * 0.25;
			double db = (field[(x * 3 + z + 1) * 33 + y + 1] - b) * 0.25;
			double dc = (field[((x + 1) * 3 + z) * 33 + y + 1] - c) * 0.25;
			double dd = (field[((x + 1) * 3 + z + 1) * 33 + y + 1] - d) * 0.25;
			for (int yy = 0; yy < 4; yy++) {
				double left = a, right = b, dl = (c - a) * 0.125, dr = (d - b) * 0.125;
				for (int xx = 0; xx < 8; xx++) {
					int index = (xx + x * 8) << 11 | z * 8 << 7 | y * 4 + yy;
					double value = left, delta = (right - left) * 0.125;
					for (int zz = 0; zz < 8; zz++) {
						blocks[index] = value > 0.0 ? (byte) 121 : 0;
						index += 128; value += delta;
					}
					left += dl; right += dr;
				}
				a += da; b += db; c += dc; d += dd;
			}
		}
		// aeu.b只替换id1；aeu.a仅产生0/121，因此该原表层遍历不改变任何块或随机状态。
		return blocks;
	}
	private double[] density(int x, int z) {
		double horizontal = 684.412, vertical = 684.412;
		scale.sample(null, x, z, 3, 3, 1.121, 1.121, 0.5);
		depth.sample(null, x, z, 3, 3, 200.0, 200.0, 0.5);
		horizontal *= 2.0;
		double[] mix = blend.sample(null, x, 0, z, 3, 33, 3, horizontal / 80.0, vertical / 160.0, horizontal / 80.0);
		double[] lo = low.sample(null, x, 0, z, 3, 33, 3, horizontal, vertical, horizontal);
		double[] hi = high.sample(null, x, 0, z, 3, 33, 3, horizontal, vertical, horizontal);
		double[] out = new double[297];
		int index = 0;
		for (int xx = 0; xx < 3; xx++) for (int zz = 0; zz < 3; zz++) {
			float fx = (xx + x - 0) / 1.0F, fz = (zz + z - 0) / 1.0F;
			float island = 100.0F - (float) Math.sqrt(fx * fx + fz * fz) * 8.0F;
			if (island > 80.0F) island = 80.0F;
			if (island < -100.0F) island = -100.0F;
			for (int y = 0; y < 33; y++) {
				double a = lo[index] / 512.0, b = hi[index] / 512.0, weight = (mix[index] / 10.0 + 1.0) / 2.0;
				double value = weight < 0.0 ? a : weight > 1.0 ? b : a + (b - a) * weight;
				value -= 8.0;
				value += island;
				if (y > 33 / 2 - 2) {
					double fade = (y - (33 / 2 - 2)) / 64.0F;
					if (fade < 0.0) fade = 0.0;
					if (fade > 1.0) fade = 1.0;
					value = value * (1.0 - fade) + -3000.0 * fade;
				}
				if (y < 8) {
					double fade = (8 - y) / (8 - 1.0F);
					value = value * (1.0 - fade) + -30.0 * fade;
				}
				out[index++] = value;
			}
		}
		return out;
	}
}
