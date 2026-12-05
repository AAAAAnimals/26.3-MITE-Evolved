package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：Stronghold 监牢（canonical {@code aid}，SHPH；9×5×11）。 */
public final class MiteStrongholdPrison extends MiteStrongholdPiece {
	public MiteStrongholdPrison() {
	}

	public MiteStrongholdPrison(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.door = this.randomDoor(rand);
		this.boundingBox = bb;
	}

	public static MiteStrongholdPrison create(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, -1, -1, 0, 9, 5, 11, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteStrongholdPrison(depth, rand, bb, dir) : null;
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		this.connectA((MiteStrongholdStartPiece) start, list, rand, 1, 1);
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical aid.a:25-46
		if (containsLiquid(world, clip)) return false;
		MiteStrongholdMaterial material = new MiteStrongholdMaterial();
		fillMaterial(world, clip, 0, 0, 0, 8, 4, 10, true, random, material);
		placeDoor(world, clip, this.door, 1, 1, 0);
		fill(world, clip, 1, 1, 10, 3, 3, 10, 0, 0, false);
		fillMaterial(world, clip, 4, 1, 1, 4, 3, 1, false, random, material);
		fillMaterial(world, clip, 4, 1, 3, 4, 3, 3, false, random, material);
		fillMaterial(world, clip, 4, 1, 7, 4, 3, 7, false, random, material);
		fillMaterial(world, clip, 4, 1, 9, 4, 3, 9, false, random, material);
		fill(world, clip, 4, 1, 4, 4, 3, 6, 101, 101, false); // aqz.bu iron bars
		fill(world, clip, 5, 1, 5, 7, 3, 5, 101, 101, false);
		placeBlock(world, 101, 0, 4, 3, 2, clip);
		placeBlock(world, 101, 0, 4, 3, 8, clip);
		int door = coordBaseMetadata(71, 3); // aqz.aQ iron door
		placeBlock(world, 71, door, 4, 1, 2, clip);
		placeBlock(world, 71, door + 8, 4, 2, 2, clip);
		placeBlock(world, 71, door, 4, 1, 8, clip);
		placeBlock(world, 71, door + 8, 4, 2, 8, clip);
		return true;
	}
}
