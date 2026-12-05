package com.mite.content;

import java.util.HashMap;
import java.util.Random;

/**
 * S1-066 洞穴网络选址/调度（canonical {@code MapGenCaveNetwork}，忠实移植）。
 *
 * <p>{@code aet:290-292} 在 {@code earliest>=139} 时以**本生成器覆写的 {@code a(...)}**（非 aer 来源±8 循环）调用；
 * 目标是区块直接取原点 stub 并 apply。含：Ocean 资格门（{@code biome != acq.b}）、距离门（>=1000 / 菌丝 >=1500）、
 * 特殊 seed(1) 原点(-14,29)、**临时 Random 替换与早退不恢复**、stub/generator 缓存消费。
 */
public final class MiteCaveNetworkMapGen {
	private static final int ORIGIN_RADIUS = 3; // canonical MapGenCaveNetwork.a = 3

	public interface World {
		long levelSeed();

		/** canonical {@code isGenAllowedInBiome = biome != acq.b(Ocean)}（经 isGenAllowedInChunk）。 */
		boolean isGenerationAllowed(int blockX, int blockZ);

		/** canonical {@code world.getDistanceFromWorldOrigin(blockX, blockZ)}。 */
		double getDistanceFromWorldOrigin(int blockX, int blockZ);
	}

	private final World world;
	/** 继承自 aer 的 RNG。非 final：允许有界定向测试注入受控 Random（行为不变）。 */
	private Random random = new Random();
	private MiteCaveNetworkStub stub;
	private int randomNumberIndex;
	private final HashMap<Integer, MiteCaveNetworkStub> cachedStubs = new HashMap<>();
	private final HashMap<Integer, MiteCaveNetworkGenerator> cachedGenerators = new HashMap<>();

	public MiteCaveNetworkMapGen(World world) {
		this.world = world;
	}

	/** canonical {@code MapGenCaveNetwork.a:11-16}（覆写，无来源循环）。 */
	public void generate(int chunkX, int chunkZ, byte[] blockIds) {
		MiteCaveNetworkStub s = this.getCaveNetworkStubAt(chunkX, chunkZ);

		if (s != null) {
			this.generateCaveNetwork(chunkX, chunkZ, blockIds, s);
		}
	}

	/** canonical {@code MapGenCaveNetwork:18-30}（生成器缓存）。 */
	private void generateCaveNetwork(int chunkX, int chunkZ, byte[] blockIds, MiteCaveNetworkStub s) {
		int hash = s.getOriginChunkCoordsHash();
		MiteCaveNetworkGenerator cg = this.cachedGenerators.get(hash);

		if (cg == null || cg.getOriginChunkX() != s.getOriginChunkX() || cg.getOriginChunkZ() != s.getOriginChunkZ()) {
			// canonical: hash collision -> Debug.setErrorMessage(...)
			cg = new MiteCaveNetworkGenerator(s);
			this.cachedGenerators.put(hash, cg);
		}

		cg.apply(chunkX, chunkZ, s.getOriginChunkX(), s.getOriginChunkZ(), blockIds);
	}

	/** canonical {@code MapGenCaveNetwork:32-51}（stub 缓存 + 特殊 seed/菌丝）。 */
	private MiteCaveNetworkStub getOrCreateCaveNetworkStub(int originChunkX, int originChunkZ, double distanceFromWorldOrigin) {
		int hash = MiteCaveNetworkStub.chunkCoordsHash(originChunkX, originChunkZ);
		MiteCaveNetworkStub s = this.cachedStubs.get(hash);

		if (s == null || s.getOriginChunkX() != originChunkX || s.getOriginChunkZ() != originChunkZ) {
			// canonical: hash collision -> Debug.setErrorMessage(...)
			boolean hasMycelium = distanceFromWorldOrigin >= 1500.0 && this.random.nextInt(8) == 0;
			long seed = this.random.nextLong();

			if (this.world.levelSeed() == 1L && originChunkX == -14 && originChunkZ == 29) {
				seed = MiteCaveNetworkStub.SPECIAL_SEED;
			}

			s = new MiteCaveNetworkStub(originChunkX, originChunkZ, 64, 48, 64, seed, hasMycelium,
					this.random.nextInt(3) > 0, this.random.nextInt(3) > 0);
			this.cachedStubs.put(hash, s);
		}

		return s;
	}

	/** canonical {@code MapGenCaveNetwork:53-95}（含临时 Random 替换/早退不恢复）。 */
	public boolean isOriginOfCaveNetwork(int chunkX, int chunkZ) {
		if (!this.world.isGenerationAllowed(chunkX * 16, chunkZ * 16)) {
			return false;
		}

		long worldSeed = this.world.levelSeed();
		this.random.setSeed(worldSeed);
		long seedA = this.random.nextLong();
		long seedB = this.random.nextLong();
		long seedC = chunkX * seedA;
		long seedD = chunkZ * seedB;
		long chunkSeed = seedC ^ seedD ^ worldSeed;
		this.random.setSeed(chunkSeed);
		this.randomNumberIndex = (int) chunkSeed & 32767;
		double distanceFromWorldOrigin = this.world.getDistanceFromWorldOrigin(chunkX * 16, chunkZ * 16);

		if (worldSeed == 1L && chunkX == -14 && chunkZ == 29) {
			this.stub = this.getOrCreateCaveNetworkStub(chunkX, chunkZ, distanceFromWorldOrigin);
			return true;
		}

		if (distanceFromWorldOrigin >= 1000.0 && this.random.nextInt(200) == 0) {
			Random rand = this.random;
			this.random = new Random();

			for (int originChunkX = chunkX + 1; originChunkX <= chunkX + ORIGIN_RADIUS; originChunkX++) {
				for (int originChunkZ = chunkZ + 1; originChunkZ <= chunkZ + ORIGIN_RADIUS; originChunkZ++) {
					if (!this.world.isGenerationAllowed(originChunkX * 16, originChunkZ * 16)) {
						return false; // canonical: 早退不恢复 this.b
					}

					if (this.isOriginOfCaveNetwork(originChunkX, originChunkZ)) {
						return false; // canonical: 早退不恢复 this.b
					}
				}
			}

			this.random = rand;
			this.stub = this.getOrCreateCaveNetworkStub(chunkX, chunkZ, distanceFromWorldOrigin);
			return true;
		}

		return false;
	}

	/** canonical {@code MapGenCaveNetwork:97-111}。 */
	public MiteCaveNetworkStub getCaveNetworkStubAt(int chunkX, int chunkZ) {
		if (!this.world.isGenerationAllowed(chunkX * 16, chunkZ * 16)) {
			return null;
		}

		for (int originChunkX = chunkX - ORIGIN_RADIUS; originChunkX <= chunkX; originChunkX++) {
			for (int originChunkZ = chunkZ - ORIGIN_RADIUS; originChunkZ <= chunkZ; originChunkZ++) {
				if (this.isOriginOfCaveNetwork(originChunkX, originChunkZ)) {
					return this.stub;
				}
			}
		}

		return null;
	}

	/** 供测试注入受控 Random。 */
	void setRandomForTest(Random r) {
		this.random = r;
	}
}
