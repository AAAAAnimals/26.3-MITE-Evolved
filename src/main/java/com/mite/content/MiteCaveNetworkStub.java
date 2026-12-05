package com.mite.content;

/**
 * S1-066 洞穴网络 Stub（canonical {@code CaveNetworkStub}，忠实移植）。
 *
 * <p>关键语义：特殊 seed {@code 2617667064333438329L} 且 origin(-14,29) → 强制 {@code has_mycelium=true} 并设置
 * legacy_seed {@code 2375913967323326907L}；{@code has_mycelium} 时**禁用液体**（water/lava 均 false）。
 */
public final class MiteCaveNetworkStub {
	public static final long SPECIAL_SEED = 2617667064333438329L;
	public static final long SPECIAL_LEGACY_SEED = 2375913967323326907L;

	private final int originChunkX;
	private final int originChunkZ;
	private final int sizeX;
	private final int sizeY;
	private final int sizeZ;
	private final long seed;
	private long legacySeed;
	private final boolean hasMycelium;
	private final boolean allowsWater;
	private final boolean allowsLava;

	public MiteCaveNetworkStub(int originChunkX, int originChunkZ, int sizeX, int sizeY, int sizeZ, long seed,
			boolean hasMycelium, boolean allowsWater, boolean allowsLava) {
		this.originChunkX = originChunkX;
		this.originChunkZ = originChunkZ;
		this.sizeX = sizeX;
		this.sizeY = sizeY;
		this.sizeZ = sizeZ;
		this.seed = seed;

		if (seed == SPECIAL_SEED && originChunkX == -14 && originChunkZ == 29) {
			hasMycelium = true;
			this.setLegacySeed(SPECIAL_LEGACY_SEED);
		}

		this.hasMycelium = hasMycelium;
		if (hasMycelium) {
			allowsWater = false;
			allowsLava = false;
		}

		this.allowsWater = allowsWater;
		this.allowsLava = allowsLava;
	}

	public MiteCaveNetworkStub setLegacySeed(long legacySeed) {
		this.legacySeed = legacySeed;
		return this;
	}

	/** canonical {@code CaveNetworkStub.getOriginChunkCoordsHash()} = adr.getChunkCoordsHash。 */
	public int getOriginChunkCoordsHash() {
		return chunkCoordsHash(this.originChunkX, this.originChunkZ);
	}

	/** canonical {@code adr.getChunkCoordsHash:2144-2148}。 */
	public static int chunkCoordsHash(int chunkX, int chunkZ) {
		int hash = 17;
		hash = hash * 31 + chunkX;
		return hash * 31 + chunkZ;
	}

	public boolean hasLegacySeed() {
		return this.getLegacySeed() != 0L;
	}

	public long getLegacySeed() {
		return this.legacySeed;
	}

	public int getOriginChunkX() {
		return this.originChunkX;
	}

	public int getOriginChunkZ() {
		return this.originChunkZ;
	}

	public int getSizeX() {
		return this.sizeX;
	}

	public int getSizeY() {
		return this.sizeY;
	}

	public int getSizeZ() {
		return this.sizeZ;
	}

	public long getSeed() {
		return this.seed;
	}

	public boolean hasMycelium() {
		return this.hasMycelium;
	}

	public boolean allowsWater() {
		return this.allowsWater;
	}

	public boolean allowsLava() {
		return this.allowsLava;
	}
}
