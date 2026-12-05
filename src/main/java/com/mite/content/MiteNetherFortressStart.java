package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * R196 {@code ago/ahg} recursive structure preparation.
 *
 * <p>The initial {@code agq} geometry, per-start component pools and Y=48..70
 * positioning follow complete pending expansion. Population adapters are
 * separately required before world-generation integration.</p>
 */
public final class MiteNetherFortressStart extends MiteStructureStart {
	private final List<MiteStructurePiece> pending = new ArrayList<>();
	private MiteNetherFortressComponentPools pools;

	public MiteNetherFortressStart() {
	}

	public MiteNetherFortressStart(Random random, int chunkX, int chunkZ) {
		super(chunkX, chunkZ);
		int x = (chunkX << 4) + 2;
		int z = (chunkZ << 4) + 2;
		// ago:8-12 -> ahg(Random,(cx<<4)+2,(cz<<4)+2)
		MiteNetherFortressStartPiece root = new MiteNetherFortressStartPiece(random, x, z);
		this.children.add(root);
		this.pools = MiteNetherFortressComponentPools.fresh();
		this.pools.reset();
		MiteNetherFortressLayout.expand(root, root, pools, children, pending, random);
		while (!pending.isEmpty()) {
			MiteStructurePiece piece = pending.remove(random.nextInt(pending.size()));
			MiteNetherFortressLayout.expand(piece, root, pools, children, pending, random);
		}
		this.recomputeBoundingBox();
		this.positionStart(random, 48, 70);
	}

	/**
 * R196 {@code agn.a/agn.b:24-35} preparation entry.  The supplied Random
	 * is deliberately the structure generator Random so a later production
	 * caller can continue with the same stream after qualification.
	 */
	public static MiteNetherFortressStart prepareIfFeatureChunk(Random random, long worldSeed,
			int chunkX, int chunkZ) {
		int regionX = chunkX >> 4;
		int regionZ = chunkZ >> 4;
		random.setSeed(regionX ^ (regionZ << 4) ^ worldSeed);
		random.nextInt();
		if (random.nextInt(3) != 0) return null;
		int expectedX = (regionX << 4) + 4 + random.nextInt(8);
		if (chunkX != expectedX) return null;
		int expectedZ = (regionZ << 4) + 4 + random.nextInt(8);
		if (chunkZ != expectedZ) return null;
		return new MiteNetherFortressStart(random, chunkX, chunkZ);
	}

	public List<MiteStructurePiece> pending() {
		return pending;
	}

	public MiteNetherFortressComponentPools pools() {
		if (pools == null) pools = MiteNetherFortressComponentPools.fresh();
		return pools;
	}

	@Override
	protected void writeFields(MiteStructureTag tag) {
	}

	@Override
	protected void readFields(MiteStructureTag tag) {
	}
}
