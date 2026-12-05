package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code ahe}: 7x9x7 Nether fortress small room. */
public final class MiteNetherFortressSmallRoom extends MiteStructurePiece {
	public MiteNetherFortressSmallRoom() {
	}

	private MiteNetherFortressSmallRoom(int depth, MiteStructureBoundingBox box, int orientation) {
		super(depth);
		this.coordBaseMode = orientation;
		this.boundingBox = box;
	}

	/** Canonical {@code ahe.a(List,Random,x,y,z,orientation,depth):21-23}. */
	public static MiteNetherFortressSmallRoom create(List<MiteStructurePiece> pieces, int x, int y, int z,
			int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(
				x, y, z, -2, 0, 0, 7, 9, 7, orientation);
		return box.minY > 10 && findIntersecting(pieces, box) == null
				? new MiteNetherFortressSmallRoom(depth, box, orientation) : null;
	}

	@Override protected void writeFields(MiteStructureTag tag) { }
	@Override protected void readFields(MiteStructureTag tag) { }

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// ahe.a:28-37
		fill(world, clip, 0, 0, 0, 6, 1, 6, 112, 112, false);
		fill(world, clip, 0, 2, 0, 6, 7, 6, 0, 0, false);
		fill(world, clip, 0, 2, 0, 1, 6, 0, 112, 112, false);
		fill(world, clip, 0, 2, 6, 1, 6, 6, 112, 112, false);
		fill(world, clip, 5, 2, 0, 6, 6, 0, 112, 112, false);
		fill(world, clip, 5, 2, 6, 6, 6, 6, 112, 112, false);
		fill(world, clip, 0, 2, 0, 0, 6, 1, 112, 112, false);
		fill(world, clip, 0, 2, 5, 0, 6, 6, 112, 112, false);
		fill(world, clip, 6, 2, 0, 6, 6, 1, 112, 112, false);
		fill(world, clip, 6, 2, 5, 6, 6, 6, 112, 112, false);
		fill(world, clip, 2, 6, 0, 4, 6, 0, 112, 112, false);
		fill(world, clip, 2, 5, 0, 4, 5, 0, 113, 113, false);
		fill(world, clip, 2, 6, 6, 4, 6, 6, 112, 112, false);
		fill(world, clip, 2, 5, 6, 4, 5, 6, 113, 113, false);
		fill(world, clip, 0, 6, 2, 0, 6, 4, 112, 112, false);
		fill(world, clip, 0, 5, 2, 0, 5, 4, 113, 113, false);
		fill(world, clip, 6, 6, 2, 6, 6, 4, 112, 112, false);
		fill(world, clip, 6, 5, 2, 6, 5, 4, 113, 113, false);

		for (int x = 0; x <= 6; x++) {
			for (int z = 0; z <= 6; z++) fillDown(world, 112, 0, x, -1, z, clip);
		}
		return true;
	}
}
