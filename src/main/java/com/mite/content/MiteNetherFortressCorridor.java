package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code ahb}: 7x8x9 Nether fortress corridor, including Mob state. */
public final class MiteNetherFortressCorridor extends MiteStructurePiece {
	private boolean mob;

	public MiteNetherFortressCorridor() {
	}

	private MiteNetherFortressCorridor(int depth, MiteStructureBoundingBox box, int orientation) {
		super(depth);
		this.coordBaseMode = orientation;
		this.boundingBox = box;
	}

	/** R196 {@code ahb.a(List,Random,x,y,z,orientation,depth):28-31}. */
	public static MiteNetherFortressCorridor create(List<MiteStructurePiece> pieces, int x, int y, int z,
			int orientation, int depth) {
		MiteStructureBoundingBox box = MiteStructureBoundingBox.oriented(
				x, y, z, -2, 0, 0, 7, 8, 9, orientation);
		return box.minY > 10 && findIntersecting(pieces, box) == null
				? new MiteNetherFortressCorridor(depth, box, orientation) : null;
	}

	@Override
	protected void writeFields(MiteStructureTag tag) {
		tag.putBoolean("Mob", mob);
	}

	@Override
	protected void readFields(MiteStructureTag tag) {
		mob = tag.requireBoolean("Mob");
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		fill(world, clip, 0, 2, 0, 6, 7, 7, 0, 0, false);
		fill(world, clip, 1, 0, 0, 5, 1, 7, 112, 112, false);
		fill(world, clip, 1, 2, 1, 5, 2, 7, 112, 112, false);
		fill(world, clip, 1, 3, 2, 5, 3, 7, 112, 112, false);
		fill(world, clip, 1, 4, 3, 5, 4, 7, 112, 112, false);
		fill(world, clip, 1, 2, 0, 1, 4, 2, 112, 112, false);
		fill(world, clip, 5, 2, 0, 5, 4, 2, 112, 112, false);
		fill(world, clip, 1, 5, 2, 1, 5, 3, 112, 112, false);
		fill(world, clip, 5, 5, 2, 5, 5, 3, 112, 112, false);
		fill(world, clip, 0, 5, 3, 0, 5, 8, 112, 112, false);
		fill(world, clip, 6, 5, 3, 6, 5, 8, 112, 112, false);
		fill(world, clip, 1, 5, 8, 5, 5, 8, 112, 112, false);
		placeBlock(world, 113, 0, 1, 6, 3, clip);
		placeBlock(world, 113, 0, 5, 6, 3, clip);
		fill(world, clip, 0, 6, 3, 0, 6, 8, 113, 113, false);
		fill(world, clip, 6, 6, 3, 6, 6, 8, 113, 113, false);
		fill(world, clip, 1, 6, 8, 5, 7, 8, 113, 113, false);
		fill(world, clip, 2, 8, 8, 4, 8, 8, 113, 113, false);
		if (!mob) {
			int y = worldY(5), x = worldX(3, 5), z = worldZ(3, 5);
			if (clip.contains(x, y, z)) {
				mob = true;
				world.fortressBlazeSpawner(x, y, z);
			}
		}
		for (int x = 0; x <= 6; x++) {
			for (int z = 0; z <= 6; z++) fillDown(world, 112, 0, x, -1, z, clip);
		}
		return true;
	}
}
