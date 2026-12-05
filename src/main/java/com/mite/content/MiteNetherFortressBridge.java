package com.mite.content;

import java.util.List;
import java.util.Random;

/**
 * R196 {@code ags}: Nether bridge component.
 *
 * <p>The recursive exits are intentionally not invoked until the complete
 * {@code ago/ahg/agp} component dispatcher is available.  The geometry and
 * placement below are the canonical {@code ags.a(world,...):25-50} body.</p>
 */
public final class MiteNetherFortressBridge extends MiteStructurePiece {
	public MiteNetherFortressBridge() {
	}

	private MiteNetherFortressBridge(int depth, MiteStructureBoundingBox box, int orientation) {
		super(depth);
		this.coordBaseMode = orientation;
		this.boundingBox = box;
	}

	/** Canonical {@code ags.a(List,Random,x,y,z,orientation,depth):19-22}. */
	public static MiteNetherFortressBridge create(List<MiteStructurePiece> pieces, Random random,
			int x, int y, int z, int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(
				x, y, z, -1, -3, 0, 5, 10, 19, orientation);
		return box.minY > 10 && findIntersecting(pieces, box) == null
				? new MiteNetherFortressBridge(depth, box, orientation) : null;
	}

	@Override
	protected void writeFields(MiteStructureTag tag) {
	}

	@Override
	protected void readFields(MiteStructureTag tag) {
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// ags.a:26-33
		fill(world, clip, 0, 3, 0, 4, 4, 18, 112, 112, false);
		fill(world, clip, 1, 5, 0, 3, 7, 18, 0, 0, false);
		fill(world, clip, 0, 5, 0, 0, 5, 18, 112, 112, false);
		fill(world, clip, 4, 5, 0, 4, 5, 18, 112, 112, false);
		fill(world, clip, 0, 2, 0, 4, 2, 5, 112, 112, false);
		fill(world, clip, 0, 2, 13, 4, 2, 18, 112, 112, false);
		fill(world, clip, 0, 0, 0, 4, 1, 3, 112, 112, false);
		fill(world, clip, 0, 0, 15, 4, 1, 18, 112, 112, false);

		for (int x = 0; x <= 4; x++) {
			for (int z = 0; z <= 2; z++) {
				fillDown(world, 112, 0, x, -1, z, clip);
				fillDown(world, 112, 0, x, -1, 18 - z, clip);
			}
		}

		// ags.a:42-49, nether brick fence (R196 id 113)
		fill(world, clip, 0, 1, 1, 0, 4, 1, 113, 113, false);
		fill(world, clip, 0, 3, 4, 0, 4, 4, 113, 113, false);
		fill(world, clip, 0, 3, 14, 0, 4, 14, 113, 113, false);
		fill(world, clip, 0, 1, 17, 0, 4, 17, 113, 113, false);
		fill(world, clip, 4, 1, 1, 4, 4, 1, 113, 113, false);
		fill(world, clip, 4, 3, 4, 4, 4, 4, 113, 113, false);
		fill(world, clip, 4, 3, 14, 4, 4, 14, 113, 113, false);
		fill(world, clip, 4, 1, 17, 4, 4, 17, 113, 113, false);
		return true;
	}
}
