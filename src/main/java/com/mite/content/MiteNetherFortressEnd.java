package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 agr: fallback bridge end, including Seed persistence and clipped placement. */
public final class MiteNetherFortressEnd extends MiteStructurePiece {
	private int seed;
	public MiteNetherFortressEnd() { }
	private MiteNetherFortressEnd(int depth, Random random, MiteStructureBoundingBox box, int orientation) {
		super(depth);
		coordBaseMode = orientation;
		boundingBox = box;
		seed = random.nextInt();
	}
	public static MiteNetherFortressEnd create(List<MiteStructurePiece> pieces, Random random,
			int x, int y, int z, int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(x, y, z, -1, -3, 0, 5, 10, 8, orientation);
		return box.minY > 10 && findIntersecting(pieces, box) == null
				? new MiteNetherFortressEnd(depth, random, box, orientation) : null;
	}
	@Override protected void writeFields(MiteStructureTag tag) { tag.putInt("Seed", seed); }
	@Override protected void readFields(MiteStructureTag tag) { seed = tag.requireInt("Seed"); }
	@Override public boolean place(MiteStructurePlacementWorld world, Random populationRandom, MiteStructureBoundingBox clip) {
		Random random = new Random(seed);
		for (int x = 0; x <= 4; x++) for (int y = 3; y <= 4; y++)
			fill(world, clip, x, y, 0, x, y, random.nextInt(8), 112, 112, false);
		fill(world, clip, 0, 5, 0, 0, 5, random.nextInt(8), 112, 112, false);
		fill(world, clip, 4, 5, 0, 4, 5, random.nextInt(8), 112, 112, false);
		for (int x = 0; x <= 4; x++)
			fill(world, clip, x, 2, 0, x, 2, random.nextInt(5), 112, 112, false);
		for (int x = 0; x <= 4; x++) for (int y = 0; y <= 1; y++)
			fill(world, clip, x, y, 0, x, y, random.nextInt(3), 112, 112, false);
		return true;
	}
}
