package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：Stronghold 下行楼梯 2（canonical {@code aik}，SHSSD；5×11×8）。 */
public final class MiteStrongholdStairsDown2 extends MiteStrongholdPiece {
	public MiteStrongholdStairsDown2() {
	}

	public MiteStrongholdStairsDown2(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.door = this.randomDoor(rand);
		this.boundingBox = bb;
	}

	public static MiteStrongholdStairsDown2 create(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, -1, -7, 0, 5, 11, 8, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteStrongholdStairsDown2(depth, rand, bb, dir) : null;
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		this.connectA((MiteStrongholdStartPiece) start, list, rand, 1, 1);
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical aik.a:25-48
		if (containsLiquid(world, clip)) return false;
		fillMaterial(world, clip, 0, 0, 0, 4, 10, 7, true, random, new MiteStrongholdMaterial());
		placeDoor(world, clip, this.door, 1, 7, 0);
		placeDoor(world, clip, MiteStrongholdDoor.A, 1, 1, 7);
		int metadata = stairMetadata(2);
		for (int i = 0; i < 6; i++) {
			placeBlock(world, 67, metadata, 1, 6 - i, 1 + i, clip);
			placeBlock(world, 67, metadata, 2, 6 - i, 1 + i, clip);
			placeBlock(world, 67, metadata, 3, 6 - i, 1 + i, clip);
			if (i < 5) {
				placeRelativeDefault(world, 98, 1, 5 - i, 1 + i, clip);
				placeRelativeDefault(world, 98, 2, 5 - i, 1 + i, clip);
				placeRelativeDefault(world, 98, 3, 5 - i, 1 + i, clip);
			}
		}
		return true;
	}
}
