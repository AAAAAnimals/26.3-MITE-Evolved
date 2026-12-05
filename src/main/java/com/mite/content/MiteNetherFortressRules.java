package com.mite.content;

import java.util.List;

/**
 * The non-geometry portion of R196 {@code agn}/{@code agp} fortress
 * preparation.  Geometry and placement remain separate until all 13 R196
 * component classes are ported; this class exists so the eventual generator
 * cannot silently use modern fortress weights or a different qualification
 * predicate.
 */
public final class MiteNetherFortressRules {
	/** canonical {@code agp:5-21}: maximum count, not maximum depth. */
	public record ComponentRule(String canonicalClass, int weight, int maximumCount, boolean allowConsecutive) {
	}

	public static final List<ComponentRule> BRIDGE_COMPONENTS = List.of(
			new ComponentRule("ags", 30, 0, true),
			new ComponentRule("agq", 10, 4, false),
			new ComponentRule("ahe", 10, 4, false),
			new ComponentRule("ahf", 10, 3, false),
			new ComponentRule("ahb", 5, 2, false),
			new ComponentRule("agv", 5, 1, false));
	public static final List<ComponentRule> CASTLE_COMPONENTS = List.of(
			new ComponentRule("agy", 25, 0, true),
			new ComponentRule("agw", 15, 5, false),
			new ComponentRule("agz", 5, 10, false),
			new ComponentRule("agx", 5, 10, false),
			new ComponentRule("agt", 10, 3, true),
			new ComponentRule("agu", 7, 2, false),
			new ComponentRule("aha", 5, 2, false));

	/**
	 * Canonical {@code agr.<init>:10-15}: the fallback piece consumes one
	 * signed {@code Random.nextInt()} at preparation time and stores it as
	 * {@code Seed}.  Do not replace this with the structure RNG at placement
	 * time; {@code agr.a:35-58} reconstructs a fresh Random from this value.
	 */
	public static int fallbackSeed(java.util.Random random) {
		return random.nextInt();
	}

	/** Canonical {@code agr.a:35-58} random draws, in placement order. */
	public static int[] fallbackPlacementRandoms(int seed) {
		java.util.Random random = new java.util.Random(seed);
		int[] draws = new int[27];
		int index = 0;
		for (int x = 0; x <= 4; x++) {
			for (int y = 3; y <= 4; y++) {
				draws[index++] = random.nextInt(8);
			}
		}
		draws[index++] = random.nextInt(8);
		draws[index++] = random.nextInt(8);
		for (int x = 0; x <= 4; x++) {
			draws[index++] = random.nextInt(5);
		}
		for (int x = 0; x <= 4; x++) {
			for (int y = 0; y <= 1; y++) {
				draws[index++] = random.nextInt(3);
			}
		}
		return draws;
	}

	private MiteNetherFortressRules() {
	}

	/** canonical {@code agn.a(int,int):24-29}; coordinates are chunk indices. */
	public static boolean isFeatureChunk(long worldSeed, int chunkX, int chunkZ) {
		return isFeatureChunk(new java.util.Random(), worldSeed, chunkX, chunkZ);
	}

	/** Retains agn's generator Random for subsequent ago construction. */
	public static boolean isFeatureChunk(java.util.Random random, long worldSeed, int chunkX, int chunkZ) {
		int regionX = chunkX >> 4;
		int regionZ = chunkZ >> 4;
		random.setSeed(regionX ^ (regionZ << 4) ^ worldSeed);
		random.nextInt();
		if (random.nextInt(3) != 0) {
			return false;
		}
		int expectedX = (regionX << 4) + 4 + random.nextInt(8);
		if (chunkX != expectedX) return false;
		int expectedZ = (regionZ << 4) + 4 + random.nextInt(8);
		return chunkZ == expectedZ;
	}
}
