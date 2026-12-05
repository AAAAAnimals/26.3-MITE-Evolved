package com.mite.content;

import java.util.IdentityHashMap;
import java.util.Map;

/** R196 {@code js.getStrongholdProximity:1782-1796} and {@code ain.a:84-134}. */
public final class MiteStrongholdProximity {
	private MiteStrongholdProximity() {
	}

	private static final Map<MiteStructureWorld, int[][]> RING_CACHE = new IdentityHashMap<>();

	public static float proximity(MiteStructurePreparationService service, int x, int z) {
		if (service == null) return 0.0F;
		MiteStructureCoord nearest = service.tryNearestStronghold(x, 64, z);
		if (nearest == null) return 0.0F;
		MiteStructureWorld world = service.world();
		double fromSpawn = distance(nearest.x - world.spawnX(), nearest.z - world.spawnZ());
		if (fromSpawn < 2000.0) return 0.0F;
		double fromHere = distance(nearest.x - x, nearest.z - z);
		float proximity = (float) (1.0 - fromHere / fromSpawn);
		return proximity < 0.0F ? 0.0F : proximity;
	}

	/** Invoked under the preparation service's owner lock, using its actual generator/store. */
	static MiteStructureCoord nearest(MiteStructureWorld world, MiteStructureGenerator generator, int x, int y, int z) {
		generator.loadStarts(world);
		generator.random.setSeed(world.worldSeed());
		long first = generator.random.nextLong();
		long second = generator.random.nextLong();
		long chunkX = (x >> 4) * first;
		long chunkZ = (z >> 4) * second;
		generator.random.setSeed(chunkX ^ chunkZ ^ world.worldSeed());
		generator.prepareSource(world, x >> 4, z >> 4);

		double bestDistance = Double.MAX_VALUE;
		MiteStructureCoord best = null;
		for (MiteStructureStart start : generator.store().view().values()) {
			if (start.isValid()) {
				// aii.a() redirects to its portal room while the transient reference exists.
				MiteStructureCoord center = start.children().get(0).center();
				int dx = center.x - x;
				int dy = center.y - y;
				int dz = center.z - z;
				// ain:104 performs int multiplication/addition before widening to double.
				double distance = dx * dx + dy * dy + dz * dz;
				if (distance < bestDistance) {
					bestDistance = distance;
					best = center;
				}
			}
		}
		if (best != null) return best;

		int[][] ring = ring(world);
		for (int i = 0; i < ring[0].length; i++) {
			MiteStructureCoord center = new MiteStructureCoord(ring[0][i] * 16 + 8, 64, ring[1][i] * 16 + 8);
			int dx = center.x - x;
			int dy = center.y - y;
			int dz = center.z - z;
			double distance = dx * dx + dy * dy + dz * dz;
			if (distance < bestDistance) {
				bestDistance = distance;
				best = center;
			}
		}
		return best;
	}

	private static synchronized int[][] ring(MiteStructureWorld world) {
		int[][] cached = RING_CACHE.get(world);
		if (cached == null) {
			cached = MiteStructureCandidateRules.strongholdRing(world);
			RING_CACHE.put(world, cached);
		}
		return cached;
	}

	private static double distance(int dx, int dz) {
		return (float) Math.sqrt((double) dx * dx + (double) dz * dz); // ls.a(double) returns float, then abw widens it.
	}
}
