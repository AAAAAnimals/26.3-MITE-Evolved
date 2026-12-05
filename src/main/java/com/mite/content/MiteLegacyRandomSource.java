package com.mite.content;

import net.minecraft.util.RandomSource;

/**
 * R196 的 population 随机源是 {@code java.util.Random}（{@code aet.this.k}，{@code aet:456-459} 用
 * {@code nextLong()/2*2+1} 播种后一直沿用）。现代 {@code performWorldGenSpawning} 要求
 * {@link RandomSource}，此适配器把调用**原样转发**给同一个 {@link java.util.Random} 实例，
 * 保证结构 → 湖 → 地牢 → 群系装饰 → 初始生物 五段共享同一随机流（{@code aet:461-528}）。
 */
public final class MiteLegacyRandomSource implements RandomSource {
	private final java.util.Random random;

	public MiteLegacyRandomSource(java.util.Random random) {
		this.random = random;
	}

	public java.util.Random unwrap() {
		return this.random;
	}

	@Override public RandomSource fork() {
		return new MiteLegacyRandomSource(new java.util.Random(this.random.nextLong()));
	}

	@Override public void setSeed(long seed) {
		this.random.setSeed(seed);
	}

	@Override public int nextInt() { return this.random.nextInt(); }

	@Override public int nextInt(int bound) { return this.random.nextInt(bound); }

	@Override public long nextLong() { return this.random.nextLong(); }

	@Override public boolean nextBoolean() { return this.random.nextBoolean(); }

	@Override public float nextFloat() { return this.random.nextFloat(); }

	@Override public double nextDouble() { return this.random.nextDouble(); }

	@Override public double nextGaussian() { return this.random.nextGaussian(); }

	@Override public net.minecraft.world.level.levelgen.PositionalRandomFactory forkPositional() {
		java.util.Random self = this.random;
		return new net.minecraft.world.level.levelgen.PositionalRandomFactory() {
			@Override public net.minecraft.util.RandomSource fromHashOf(String name) {
				return new MiteLegacyRandomSource(new java.util.Random(self.nextLong() ^ name.hashCode()));
			}
			@Override public net.minecraft.util.RandomSource fromSeed(long seed) {
				return new MiteLegacyRandomSource(new java.util.Random(seed));
			}
			@Override public net.minecraft.util.RandomSource at(int x, int y, int z) {
				return new MiteLegacyRandomSource(new java.util.Random(self.nextLong() ^ net.minecraft.world.level.ChunkPos.pack(x, z) ^ y));
			}

			@Override public void parityConfigString(StringBuilder builder) {
				builder.append("MiteLegacyRandomSource");
			}
		};
	}
}
