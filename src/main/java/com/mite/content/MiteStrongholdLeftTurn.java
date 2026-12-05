package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：Stronghold 左转件（canonical {@code ahz}，SHLT；5×5×5）。 */
public class MiteStrongholdLeftTurn extends MiteStrongholdPiece {
	public MiteStrongholdLeftTurn() {
	}

	public MiteStrongholdLeftTurn(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.door = this.randomDoor(rand);
		this.boundingBox = bb;
	}

	public static MiteStrongholdLeftTurn create(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, -1, -1, 0, 5, 5, 5, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteStrongholdLeftTurn(depth, rand, bb, dir) : null;
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		MiteStrongholdStartPiece s = (MiteStrongholdStartPiece) start;
		if (this.coordBaseMode != 2 && this.coordBaseMode != 3) {
			this.connectC(s, list, rand, 1, 1);
		} else {
			this.connectB(s, list, rand, 1, 1);
		}
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical ahz.a:30-43
		if (containsLiquid(world, clip)) return false;
		fillMaterial(world, clip, 0, 0, 0, 4, 4, 4, true, random, new MiteStrongholdMaterial());
		placeDoor(world, clip, this.door, 1, 1, 0);
		if (this.coordBaseMode != 2 && this.coordBaseMode != 3) {
			fill(world, clip, 4, 1, 1, 4, 3, 3, 0, 0, false);
		} else {
			fill(world, clip, 0, 1, 1, 0, 3, 3, 0, 0, false);
		}
		return true;
	}
}
