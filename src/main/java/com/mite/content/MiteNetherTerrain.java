package com.mite.content;

import java.util.Random;

/** R196 aep 构造、a(int,int,byte[])、b(int,int,byte[])及密度重载。
 * 数组(x*16+z)*128+y；此类只负责地形/表层，洞穴和结构由后续驱动按aep.d顺序接入。
 */
public final class MiteNetherTerrain {
	private final Random random;
	private final MiteNoiseOctaves low, high, blend, surface, thickness, scale, depth;
	public static final int NETHERRACK = 87, SOUL_SAND = 88, GRAVEL = 13, LAVA = 11;
	// mantleOrCore使用端口codec已核的原id。
	private final int mantle;

	public MiteNetherTerrain(long seed, int mantleId) {
		random = new Random(seed);
		low = new MiteNoiseOctaves(random, 16);
		high = new MiteNoiseOctaves(random, 16);
		blend = new MiteNoiseOctaves(random, 8);
		surface = new MiteNoiseOctaves(random, 4);
		thickness = new MiteNoiseOctaves(random, 4);
		scale = new MiteNoiseOctaves(random, 10);
		depth = new MiteNoiseOctaves(random, 16);
		mantle = mantleId;
	}

	/** aep.i: same provider-owned stream, including the post-constructor/no-terrain state. */
	Random currentRandom() { return random; }

	/** aep.d:185-188；返回表层之后的Random供population链继续消费。 */
	public Random generate(int cx, int cz, byte[] blocks) {
		if (blocks.length != 32768) throw new IllegalArgumentException("Nether terrain requires 32768 bytes");
		random.setSeed(cx * 341873128712L + cz * 132897987541L);
		double[] field = density(cx * 4, cz * 4);
		for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) for (int y = 0; y < 16; y++) {
			double a = field[(x * 5 + z) * 17 + y];
			double b = field[(x * 5 + z + 1) * 17 + y];
			double c = field[((x + 1) * 5 + z) * 17 + y];
			double d = field[((x + 1) * 5 + z + 1) * 17 + y];
			double da = (field[(x * 5 + z) * 17 + y + 1] - a) * 0.125;
			double db = (field[(x * 5 + z + 1) * 17 + y + 1] - b) * 0.125;
			double dc = (field[((x + 1) * 5 + z) * 17 + y + 1] - c) * 0.125;
			double dd = (field[((x + 1) * 5 + z + 1) * 17 + y + 1] - d) * 0.125;
			for (int yy = 0; yy < 8; yy++) {
				double left = a, right = b, dxLeft = (c - a) * 0.25, dxRight = (d - b) * 0.25;
				for (int xx = 0; xx < 4; xx++) {
					int index = (xx + x * 4) << 11 | z * 4 << 7 | y * 8 + yy;
					double value = left, dz = (right - left) * 0.25;
					for (int zz = 0; zz < 4; zz++) {
						int id = y * 8 + yy < 32 ? LAVA : 0;
						if (value > 0.0) id = NETHERRACK;
						blocks[index] = (byte) id;
						index += 128;
						value += dz;
					}
					left += dxLeft; right += dxRight;
				}
				a += da; b += db; c += dc; d += dd;
			}
		}
		replaceSurface(cx, cz, blocks);
		return random;
	}

	/**
	 * Replays the R196 terrain/replace-surface Random consumption for
	 * {@code aep.d:185-190}.  The returned instance is the population Random
	 * after terrain and surface generation; callers must not use a fresh
	 * feature seed here.  A temporary block array is intentional: modern
	 * terrain has already been written when decoration runs.
	 */
	public Random populationRandom(int cx, int cz) {
		return generate(cx, cz, new byte[32768]);
	}

	private void replaceSurface(int cx, int cz, byte[] blocks) {
		double step = 0.03125;
		double[] sand = surface.sample(null, cx * 16, cz * 16, 0, 16, 16, 1, step, step, 1.0);
		double[] gravel = surface.sample(null, cx * 16, 109, cz * 16, 16, 1, 16, step, 1.0, step);
		double[] thick = thickness.sample(null, cx * 16, cz * 16, 0, 16, 16, 1, step * 2.0, step * 2.0, step * 2.0);
		for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
			boolean soul = sand[z + x * 16] + random.nextDouble() * 0.2 > 0.0;
			boolean grit = gravel[z + x * 16] + random.nextDouble() * 0.2 > 0.0;
			int size = (int) (thick[z + x * 16] / 3.0 + 3.0 + random.nextDouble() * 0.25);
			int remaining = -1;
			byte top = (byte) NETHERRACK, filler = (byte) NETHERRACK;
			for (int y = 127; y >= 0; y--) {
				int index = (x * 16 + z) * 128 + y;
				if (y < 127 - random.nextInt(5) && y > 0) {
					byte id = blocks[index];
					if (id == 0) remaining = -1;
					else if (id == NETHERRACK) {
						if (remaining == -1) {
							if (size <= 0) { top = 0; filler = (byte) NETHERRACK; }
							else if (y >= 60 && y <= 65) {
								top = (byte) NETHERRACK; filler = (byte) NETHERRACK;
								if (grit) top = (byte) GRAVEL;
								if (grit) filler = (byte) NETHERRACK;
								if (soul) top = (byte) SOUL_SAND;
								if (soul) filler = (byte) SOUL_SAND;
							}
							if (y < 64 && top == 0) top = (byte) LAVA;
							remaining = size;
							blocks[index] = y >= 63 ? top : filler;
						} else if (remaining > 0) { remaining--; blocks[index] = filler; }
					}
				} else blocks[index] = (byte) mantle;
			}
		}
	}

	private double[] density(int x, int z) {
		double horizontal = 684.412, vertical = 2053.236;
		// 原先两组虽不影响最终密度，仍按aep顺序计算，保留实现链。
		double[] g = scale.sample(null, x, 0, z, 5, 1, 5, 1.0, 0.0, 1.0);
		double[] h = depth.sample(null, x, 0, z, 5, 1, 5, 100.0, 0.0, 100.0);
		double[] mix = blend.sample(null, x, 0, z, 5, 17, 5, horizontal / 80.0, vertical / 60.0, horizontal / 80.0);
		double[] lo = low.sample(null, x, 0, z, 5, 17, 5, horizontal, vertical, horizontal);
		double[] hi = high.sample(null, x, 0, z, 5, 17, 5, horizontal, vertical, horizontal);
		double[] profile = new double[17], out = new double[425];
		for (int y = 0; y < 17; y++) {
			profile[y] = Math.cos(y * Math.PI * 6.0 / 17) * 2.0;
			double edge = y;
			if (y > 17 / 2) edge = 17 - 1 - y;
			if (edge < 4.0) { edge = 4.0 - edge; profile[y] -= edge * edge * edge * 10.0; }
		}
		int index = 0;
		for (int xx = 0; xx < 5; xx++) for (int zz = 0; zz < 5; zz++) {
			for (int y = 0; y < 17; y++) {
				double a = lo[index] / 512.0, b = hi[index] / 512.0, weight = (mix[index] / 10.0 + 1.0) / 2.0;
				double value = weight < 0.0 ? a : weight > 1.0 ? b : a + (b - a) * weight;
				value -= profile[y];
				if (y > 17 - 4) {
					double weightTop = (y - (17 - 4)) / 3.0F;
					value = value * (1.0 - weightTop) + -10.0 * weightTop;
				}
				// aep.var19恒0.0，y>=0，底部附加分支不可达。
				out[index++] = value;
			}
		}
		return out;
	}
}
