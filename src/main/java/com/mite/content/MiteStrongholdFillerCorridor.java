package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：Stronghold 填充走廊（canonical {@code ahx}，SHFC；Steps 字段；createBox 特殊收缩）。 */
public final class MiteStrongholdFillerCorridor extends MiteStrongholdPiece {
	private int steps;

	public MiteStrongholdFillerCorridor() {
	}

	public MiteStrongholdFillerCorridor(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
		this.steps = dir != 2 && dir != 0 ? bb.sizeX() : bb.sizeZ();
	}

	/** canonical {@code ahx.a(List,Random,x,y,z,dir):29-47}。 */
	public static MiteStructureBoundingBox createBox(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, -1, -1, 0, 5, 5, 4, dir);
		MiteStructurePiece existing = MiteStructurePiece.findIntersecting(list, bb);
		if (existing == null) {
			return null;
		}
		if (existing.boundingBox().minY == bb.minY) {
			for (int var9 = 3; var9 >= 1; var9--) {
				MiteStructureBoundingBox cand = MiteStructureBoundingBox.oriented(x, y, z, -1, -1, 0, 5, 5, var9 - 1, dir);
				if (!existing.boundingBox().intersects(cand)) {
					return MiteStructureBoundingBox.oriented(x, y, z, -1, -1, 0, 5, 5, var9, dir);
				}
			}
		}
		return null;
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical ahx.a:49-78
		if (containsLiquid(world, clip)) return false;
		for (int step = 0; step < this.steps; step++) {
			placeBlock(world, 98, 0, 0, 0, step, clip);
			placeBlock(world, 98, 0, 1, 0, step, clip);
			placeBlock(world, 98, 0, 2, 0, step, clip);
			placeBlock(world, 98, 0, 3, 0, step, clip);
			placeBlock(world, 98, 0, 4, 0, step, clip);
			for (int y = 1; y <= 3; y++) {
				placeBlock(world, 98, 0, 0, y, step, clip);
				placeBlock(world, 0, 0, 1, y, step, clip);
				placeBlock(world, 0, 0, 2, y, step, clip);
				placeBlock(world, 0, 0, 3, y, step, clip);
				placeBlock(world, 98, 0, 4, y, step, clip);
			}
			placeBlock(world, 98, 0, 0, 4, step, clip);
			placeBlock(world, 98, 0, 1, 4, step, clip);
			placeBlock(world, 98, 0, 2, 4, step, clip);
			placeBlock(world, 98, 0, 3, 4, step, clip);
			placeBlock(world, 98, 0, 4, 4, step, clip);
		}
		return true;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putInt("Steps", this.steps);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.steps = t.requireInt("Steps");
	}
}
