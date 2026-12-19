package com.mite.content;

import java.util.Random;

/**
 * S1-066 结构准备：四类结构候选判定（canonical {@code agg.aiw.ahq.ahh.a(int,int)} 逐式移植）。
 *
 * <p>明确来源（{@link MiteStructureWorld}）：world seed、群系 id、世界日、村庄条件、出生点、锦标赛标记。
 * 群系 id 常量为 canonical {@code acq} 字段：Plains=1 Desert=2 ExtremeHills=3 Forest=4 Taiga=5 Swampland=6
 * IcePlains=12 IceMountains=13 DesertHills=17 ForestHills=18 TaigaHills=19 ExtremeHillsEdge=20 Jungle=21 JungleHills=22。
 */
public final class MiteStructureCandidateRules {
	/** aiw.e。 */
	public static final int[] VILLAGE_BIOMES = { 1, 2 };
	/** ahq.e。 */
	public static final int[] STRONGHOLD_BIOMES = { 2, 4, 3, 6, 5, 12, 13, 17, 18, 20, 21, 22 };
	/** ahh.e。 */
	public static final int[] TEMPLE_BIOMES = { 2, 17, 21, 22, 6 };
	/** acq.canHaveMineshafts()=isHillyOrMountainous()。 */
	public static final int[] MINESHAFT_HILLY = { 3, 13, 17, 18, 19, 20, 22 };

	private MiteStructureCandidateRules() {
	}

	/** canonical {@code agg.a(chunk_x,chunk_z):24-30}（消耗 rand：nextFloat + 条件 nextInt(80)）。 */
	public static boolean mineshaft(MiteStructureWorld world, Random rand, int cx, int cz) {
		if (rand.nextFloat() >= 0.005F) {
			return false;
		}
		return canHaveMineshafts(world.biomeIdAt(cx * 16, cz * 16))
				&& rand.nextInt(80) < Math.max(Math.abs(cx), Math.abs(cz));
	}

	private static boolean canHaveMineshafts(int biomeId) {
		for (int b : MINESHAFT_HILLY) {
			if (b == biomeId) {
				return true;
			}
		}
		return false;
	}

	/** canonical {@code acq.canHaveMineshafts()}（公开供 world 适配复用）。 */
	public static boolean isMineshaftBiome(int biomeId) {
		return canHaveMineshafts(biomeId);
	}

	// Only the two local Random draws depend exclusively on the mixed seed. A 17x17
	// source window touches at most two adjacent regions per axis, hence four slots.
	// Owned by one serialized generator. Never cache a world, biome or eligibility result.
	static final class RegionOffsets {
		private final long[] seeds = new long[4];
		private final int[] offsets = new int[4];
		private int valid;

		private int get(int slot, long seed) {
			int bit = 1 << slot;
			if ((valid & bit) == 0 || seeds[slot] != seed) {
				offsets[slot] = drawOffset(seed);
				seeds[slot] = seed;
				valid |= bit;
			}
			return offsets[slot];
		}
	}

	private static int drawOffset(long seed) {
		Random random = new Random(seed);
		return (random.nextInt(20) << 8) | random.nextInt(20);
	}

	private static boolean matchesRegion(long seed, int cx, int cz, long salt, RegionOffsets cache) {
		int rx = (cx < 0 ? cx - 39 : cx) / 40;
		int rz = (cz < 0 ? cz - 39 : cz) / 40;
		long mixed = rx * 341873128712L + rz * 132897987541L + seed + salt;
		int slot = ((rx & 1) << 1) | (rz & 1);
		int offset = cache == null ? drawOffset(mixed) : cache.get(slot, mixed);
		return cx == rx * 40 + (offset >>> 8) && cz == rz * 40 + (offset & 255);
	}

	/** aiw:33-73. Evaluate all live prerequisites before consulting the local offsets. */
	public static boolean village(MiteStructureWorld world, int cx, int cz) {
		return village(world, cx, cz, null);
	}

	static boolean village(MiteStructureWorld world, int cx, int cz, RegionOffsets cache) {
		if (world.isInTournamentMode() || world.dayOfWorld() < 60 || world.villageConditions() < 16) return false;
		return matchesRegion(world.worldSeed(), cx, cz, 10387312L, cache)
				&& world.areBiomesViable(cx * 16 + 8, cz * 16 + 8, 0, VILLAGE_BIOMES);
	}

	/** ahh:33-62. The temple salt is independent of the shared generation RNG. */
	public static boolean temple(MiteStructureWorld world, int cx, int cz) {
		return temple(world, cx, cz, null);
	}

	static boolean temple(MiteStructureWorld world, int cx, int cz, RegionOffsets cache) {
		if (!matchesRegion(world.worldSeed(), cx, cz, 14357617L, cache)) return false;
		int biome = world.biomeIdAt(cx * 16 + 8, cz * 16 + 8);
		for (int b : TEMPLE_BIOMES) {
			if (b == biome) return true;
		}
		return false;
	}

	/**
	 * canonical {@code ahq.a(par1,par2):41-78}：首次调用计算 3 个环坐标（局部 Random = worldSeed），
	 * 之后仅做坐标相等判定。返回长度 3 的 {@code {x,z}} 数组。
	 */
	public static int[][] strongholdRing(MiteStructureWorld world) {
		int[] ringX = new int[3];
		int[] ringZ = new int[3];
		Random var3 = new Random();
		var3.setSeed(world.worldSeed());
		double angle = var3.nextDouble() * Math.PI * 2.0;
		int var6 = 1;
		int i = 3;
		double h = 32.0 * 16.0;
		for (int var7 = 0; var7 < ringX.length; var7++) {
			double dist = (1.25 * var6 + var3.nextDouble()) * h * var6;
			int var10 = (int) Math.round(Math.cos(angle) * dist);
			int var11 = (int) Math.round(Math.sin(angle) * dist);
			int[] hit = world.findStrongholdBiome((var10 << 4) + 8, (var11 << 4) + 8, 112, STRONGHOLD_BIOMES, var3);
			if (hit != null) {
				var10 = hit[0] >> 4;
				var11 = hit[1] >> 4;
			}
			ringX[var7] = var10;
			ringZ[var7] = var11;
			angle += (Math.PI * 2) * var6 / i;
			if (var7 == i) {
				var6 += 2 + var3.nextInt(5);
				i = i + 1 + var3.nextInt(2);
			}
		}
		return new int[][] { ringX, ringZ };
	}

	/** canonical {@code ahq.a} 尾部：坐标是否命中已算环。 */
	public static boolean strongholdInRing(int[][] ring, int cx, int cz) {
		for (int j = 0; j < ring[0].length; j++) {
			if (cx == ring[0][j] && cz == ring[1][j]) {
				return true;
			}
		}
		return false;
	}
}
