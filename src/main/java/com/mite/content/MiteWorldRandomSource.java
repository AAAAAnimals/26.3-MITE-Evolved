package com.mite.content;

import java.util.Random;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.BitRandomSource;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;

/**
 * R196 abw:33 world.s is one java.util.Random, shared by js:871 block catch-up
 * and underworld biome decoration (ChunkProviderUnderworld:313), distinct from
 * the provider's hellRNG and the overworld population Random.
 * Keep that actual JDK carrier, including its atomic seed retry and Gaussian
 * cache/reset behavior; do not replace world.s with per-thread/per-chunk RNGs.
 * The host's BitRandomSource and positional-factory APIs are adapters only.
 */
public final class MiteWorldRandomSource implements BitRandomSource {
    private final CanonicalRandom random;

    public MiteWorldRandomSource(long seed) {
        this.random = new CanonicalRandom(seed);
    }

    /**
     * Returns the actual R196 world.s carrier for APIs that require java.util.Random.
     * No fork, replacement or seed copy: reseeding/consumption must affect the world's stream.
     */
    public static Random requireJavaRandom(RandomSource source) {
        if (!(source instanceof MiteWorldRandomSource worldRandom)) {
            throw new IllegalStateException("R196 world.s requires MiteWorldRandomSource, got "
                    + (source == null ? "null" : source.getClass().getName()));
        }
        return worldRandom.random;
    }

    @Override public int next(int bits) { return this.random.nextBits(bits); }
    @Override public void setSeed(long seed) { this.random.setSeed(seed); }
    @Override public int nextInt() { return this.random.nextInt(); }
    @Override public int nextInt(int bound) { return this.random.nextInt(bound); }
    @Override public long nextLong() { return this.random.nextLong(); }
    @Override public boolean nextBoolean() { return this.random.nextBoolean(); }
    @Override public float nextFloat() { return this.random.nextFloat(); }
    @Override public double nextDouble() { return this.random.nextDouble(); }
    @Override public double nextGaussian() { return this.random.nextGaussian(); }

    @Override
    public RandomSource fork() {
        return new MiteWorldRandomSource(this.random.nextLong());
    }

    @Override
    public PositionalRandomFactory forkPositional() {
        // Host LegacyRandomSource:27-28 consumes one parent long here; queries
        // on the returned immutable factory must not consume the parent again.
        return new LegacyRandomSource.LegacyPositionalRandomFactory(this.random.nextLong());
    }

    private static final class CanonicalRandom extends Random {
        private static final long serialVersionUID = 196L;

        private CanonicalRandom(long seed) {
            super(seed);
        }

        private int nextBits(int bits) {
            return super.next(bits);
        }
    }
}
