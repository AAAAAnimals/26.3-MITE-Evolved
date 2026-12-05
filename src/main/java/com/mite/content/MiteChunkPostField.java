package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * R196 {@code ChunkPostField}（{@code ChunkPostField.java:1-107}）：确定性「区块 post 场」——按区块网格与
 * `getChunkCoordsHash(cx,cz) * hashed_type * hashed_world_seed` 派生 seed，逐区块判定是否产生一个 post 点
 * （地下世界菌丝放置用；{@code abw.createMyceliumPostField:271-275} 以 `type=1, radius=24, chance=0.0625` 构建）。
 *
 * <p>逐式保留：构造 `new Random(type); nextInt(); nextLong()`（hashed_type）；`field_chunk_range=(radius-1)/16+1`；
 * 每区块 `random.setSeed(seed); nextInt(); nextFloat()<chance → ChunkPost(cx,cz, nextInt(16), nextInt(16), seed)`；
 * `getNearestPostTo` 取半径²内最近者。
 */
public final class MiteChunkPostField {
	public static final int TYPE_FOG_DENSITY = 0;
	public static final int TYPE_UNDERWORLD_MYCELIUM = 1;

	private final Random random;
	private final int type;
	private final long hashedType;
	private final long hashedWorldSeed;
	private final int postMaxRadiusOfEffect;
	private final int postMaxRadiusOfEffectSq;
	private final int fieldChunkRange;
	private final int fieldSizeInChunks;
	private final int fieldNumChunks;
	private final float chanceOfPostPerChunk;
	private int lastOriginChunkX = Integer.MIN_VALUE;
	private int lastOriginChunkZ = Integer.MIN_VALUE;
	private List<MiteChunkPost> postList;

	public MiteChunkPostField(int type, long hashedWorldSeed, int postMaxRadiusOfEffect, float chanceOfPostPerChunk) {
		this.random = new Random(type);
		this.type = type;
		this.random.nextInt();
		this.hashedType = this.random.nextLong();
		this.hashedWorldSeed = hashedWorldSeed;
		this.postMaxRadiusOfEffect = postMaxRadiusOfEffect;
		this.postMaxRadiusOfEffectSq = postMaxRadiusOfEffect * postMaxRadiusOfEffect;
		this.fieldChunkRange = postMaxRadiusOfEffect < 1 ? 0 : (postMaxRadiusOfEffect - 1) / 16 + 1;
		this.fieldSizeInChunks = this.fieldChunkRange * 2 + 1;
		this.fieldNumChunks = this.fieldSizeInChunks * this.fieldSizeInChunks;
		this.chanceOfPostPerChunk = chanceOfPostPerChunk;
	}

	/** R196 {@code adr.getChunkCoordsHash:2144-2148}. */
	public static int getChunkCoordsHash(int chunkX, int chunkZ) {
		int hash = 17;
		hash = hash * 31 + chunkX;
		return hash * 31 + chunkZ;
	}

	/** R196 {@code adr.getChunkCoordFromBlockCoord:1916}. */
	public static int getChunkCoordFromBlockCoord(int blockCoord) {
		return blockCoord >> 4;
	}

	private boolean doesPostFieldRequireRegeneration(int chunkX, int chunkZ) {
		return this.postList == null || this.lastOriginChunkX != chunkX || this.lastOriginChunkZ != chunkZ;
	}

	public void generateFieldIfRequired(int chunkX, int chunkZ) {
		if (!doesPostFieldRequireRegeneration(chunkX, chunkZ)) {
			return;
		}
		this.lastOriginChunkX = chunkX;
		this.lastOriginChunkZ = chunkZ;
		if (this.postList == null) {
			this.postList = new ArrayList<>();
		} else {
			this.postList.clear();
		}

		for (int chunkDx = -this.fieldChunkRange; chunkDx <= this.fieldChunkRange; chunkDx++) {
			for (int chunkDz = -this.fieldChunkRange; chunkDz <= this.fieldChunkRange; chunkDz++) {
				int cx = this.lastOriginChunkX + chunkDx;
				int cz = this.lastOriginChunkZ + chunkDz;
				long seed = (long) getChunkCoordsHash(cx, cz) * this.hashedType * this.hashedWorldSeed;
				this.random.setSeed(seed);
				this.random.nextInt();
				if (this.random.nextFloat() < this.chanceOfPostPerChunk) {
					this.postList.add(new MiteChunkPost(cx, cz, this.random.nextInt(16), this.random.nextInt(16), seed));
				}
			}
		}
	}

	public int getPostMaxRadiusOfEffect() {
		return this.postMaxRadiusOfEffect;
	}

	public int getPostMaxRadiusOfEffectSq() {
		return this.postMaxRadiusOfEffectSq;
	}

	public List<MiteChunkPost> getNearbyPosts(int chunkX, int chunkZ) {
		generateFieldIfRequired(chunkX, chunkZ);
		return this.postList;
	}

	public List<MiteChunkPost> getNearbyPostsForBlockCoords(int x, int z) {
		return getNearbyPosts(getChunkCoordFromBlockCoord(x), getChunkCoordFromBlockCoord(z));
	}

	public MiteChunkPost getNearestPostTo(double posX, double posZ) {
		List<MiteChunkPost> posts = getNearbyPosts(
				getChunkCoordFromBlockCoord((int) Math.floor(posX)), getChunkCoordFromBlockCoord((int) Math.floor(posZ)));
		MiteChunkPost nearest = null;
		double shortest = 0.0;
		for (MiteChunkPost post : posts) {
			double distanceSq = post.getDistanceSqFromPosXZ(posX, posZ);
			if (!(distanceSq > this.postMaxRadiusOfEffectSq) && (nearest == null || distanceSq < shortest)) {
				nearest = post;
				shortest = distanceSq;
			}
		}
		return nearest;
	}

	public double getDistanceToNearestPost(double posX, double posZ) {
		MiteChunkPost nearest = getNearestPostTo(posX, posZ);
		return nearest == null ? -1.0 : nearest.getDistanceFromPosXZ(posX, posZ);
	}

	/** 便于守卫/调试：构造参数字段读取。 */
	public int type() {
		return this.type;
	}
}
