package com.mite.content;

/**
 * R196 {@code ChunkPost}（{@code ChunkPost.java:1-76}）：地下世界菌丝 post 场的单点（区块内本地坐标 + 世界种子派生 seed + 距离助手）。
 */
public final class MiteChunkPost {
	private final int chunkX;
	private final int chunkZ;
	private final int x;
	private final int z;
	private final double posX;
	private final double posZ;
	private final long seed;

	public MiteChunkPost(int chunkX, int chunkZ, int localX, int localZ, long seed) {
		this.chunkX = chunkX;
		this.chunkZ = chunkZ;
		this.x = chunkX * 16 + localX;
		this.z = chunkZ * 16 + localZ;
		this.posX = this.x + 0.5;
		this.posZ = this.z + 0.5;
		this.seed = seed;
	}

	public int getChunkX() {
		return this.chunkX;
	}

	public int getChunkZ() {
		return this.chunkZ;
	}

	public int getNonLocalBlockPosX() {
		return this.x;
	}

	public int getNonLocalBlockPosZ() {
		return this.z;
	}

	public double getNonLocalPosX() {
		return this.posX;
	}

	public double getNonLocalPosZ() {
		return this.posZ;
	}

	public long getSeed() {
		return this.seed;
	}

	public double getDistanceSqFromBlockCoords(int bx, int bz) {
		double dx = this.x - bx;
		double dz = this.z - bz;
		return dx * dx + dz * dz;
	}

	public double getDistanceSqFromPosXZ(double px, double pz) {
		double dx = this.posX - px;
		double dz = this.posZ - pz;
		return dx * dx + dz * dz;
	}

	public double getDistanceFromBlockCoords(int bx, int bz) {
		return Math.sqrt(getDistanceSqFromBlockCoords(bx, bz));
	}

	public double getDistanceFromPosXZ(double px, double pz) {
		return Math.sqrt(getDistanceSqFromPosXZ(px, pz));
	}
}
