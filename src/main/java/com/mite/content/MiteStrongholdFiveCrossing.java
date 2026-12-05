package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：Stronghold 五向交叉（canonical {@code ahy}，SH5C；10×9×11；四向布尔）。 */
public final class MiteStrongholdFiveCrossing extends MiteStrongholdPiece {
	private boolean leftLow;
	private boolean leftHigh;
	private boolean rightLow;
	private boolean rightHigh;

	public MiteStrongholdFiveCrossing() {
	}

	public MiteStrongholdFiveCrossing(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.door = this.randomDoor(rand);
		this.boundingBox = bb;
		this.leftLow = rand.nextBoolean();
		this.leftHigh = rand.nextBoolean();
		this.rightLow = rand.nextBoolean();
		this.rightHigh = rand.nextInt(3) > 0;
	}

	public static MiteStrongholdFiveCrossing create(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, -4, -3, 0, 10, 9, 11, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteStrongholdFiveCrossing(depth, rand, bb, dir) : null;
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		MiteStrongholdStartPiece s = (MiteStrongholdStartPiece) start;
		int var4 = 3;
		int var5 = 5;
		if (this.coordBaseMode == 1 || this.coordBaseMode == 2) {
			var4 = 8 - var4;
			var5 = 8 - var5;
		}
		this.connectA(s, list, rand, 5, 1);
		if (this.leftLow) {
			this.connectB(s, list, rand, var4, 1);
		}
		if (this.leftHigh) {
			this.connectB(s, list, rand, var5, 7);
		}
		if (this.rightLow) {
			this.connectC(s, list, rand, var4, 1);
		}
		if (this.rightHigh) {
			this.connectC(s, list, rand, var5, 7);
		}
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putBoolean("leftLow", this.leftLow);
		t.putBoolean("leftHigh", this.leftHigh);
		t.putBoolean("rightLow", this.rightLow);
		t.putBoolean("rightHigh", this.rightHigh);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.leftLow = t.requireBoolean("leftLow");
		this.leftHigh = t.requireBoolean("leftHigh");
		this.rightLow = t.requireBoolean("rightLow");
		this.rightHigh = t.requireBoolean("rightHigh");
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical ahy.a:74-114
		if (containsLiquid(world, clip)) return false;
		fillMaterial(world, clip, 0, 0, 0, 9, 8, 10, true, random, new MiteStrongholdMaterial());
		placeDoor(world, clip, this.door, 4, 3, 0);
		if (this.leftLow) fill(world, clip, 0, 3, 1, 0, 5, 3, 0, 0, false);
		if (this.rightLow) fill(world, clip, 9, 3, 1, 9, 5, 3, 0, 0, false);
		if (this.leftHigh) fill(world, clip, 0, 5, 7, 0, 7, 9, 0, 0, false);
		if (this.rightHigh) fill(world, clip, 9, 5, 7, 9, 7, 9, 0, 0, false);
		fill(world, clip, 5, 1, 10, 7, 3, 10, 0, 0, false);
		fillMaterial(world, clip, 1, 2, 1, 8, 2, 6, false, random, new MiteStrongholdMaterial());
		fillMaterial(world, clip, 4, 1, 5, 4, 4, 9, false, random, new MiteStrongholdMaterial());
		fillMaterial(world, clip, 8, 1, 5, 8, 4, 9, false, random, new MiteStrongholdMaterial());
		fillMaterial(world, clip, 1, 4, 7, 3, 4, 9, false, random, new MiteStrongholdMaterial());
		fillMaterial(world, clip, 1, 3, 5, 3, 3, 6, false, random, new MiteStrongholdMaterial());
		fill(world, clip, 1, 3, 4, 3, 3, 4, 44, 44, false);
		fill(world, clip, 1, 4, 6, 3, 4, 6, 44, 44, false);
		fillMaterial(world, clip, 5, 1, 7, 7, 1, 8, false, random, new MiteStrongholdMaterial());
		fill(world, clip, 5, 1, 9, 7, 1, 9, 44, 44, false);
		fill(world, clip, 5, 2, 7, 7, 2, 7, 44, 44, false);
		fill(world, clip, 4, 5, 7, 4, 5, 9, 44, 44, false);
		fill(world, clip, 8, 5, 7, 8, 5, 9, 44, 44, false);
		fill(world, clip, 5, 5, 7, 7, 5, 9, 43, 43, false); // aqz.ao double slab
		placeRelativeAdjusted(world, 50, 6, 5, 6, 3, clip);
		return true;
	}
}
