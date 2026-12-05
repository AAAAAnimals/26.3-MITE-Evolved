package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：Stronghold 下行楼梯（canonical {@code aih}，SHSD；5×11×5；Source 字段；start 件基类）。 */
public class MiteStrongholdStairsDown extends MiteStrongholdPiece {
	private boolean source;

	public MiteStrongholdStairsDown() {
	}

	/** canonical {@code aih:10-23}（source 起点构造）。 */
	public MiteStrongholdStairsDown(int depth, Random rand, int x, int z) {
		super(depth);
		this.source = true;
		this.coordBaseMode = rand.nextInt(4);
		this.door = MiteStrongholdDoor.A;
		this.boundingBox = new MiteStructureBoundingBox(x, 64, z, x + 5 - 1, 74, z + 5 - 1);
	}

	/** canonical {@code aih:25-31}。 */
	public MiteStrongholdStairsDown(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.source = false;
		this.coordBaseMode = dir;
		this.door = this.randomDoor(rand);
		this.boundingBox = bb;
	}

	public static MiteStrongholdStairsDown create(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, -1, -7, 0, 5, 11, 5, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteStrongholdStairsDown(depth, rand, bb, dir) : null;
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		MiteStrongholdStartPiece s = (MiteStrongholdStartPiece) start;
		if (this.source) {
			MiteStrongholdPieces.force(s, "SH5C");
		}
		this.connectA(s, list, rand, 1, 1);
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putBoolean("Source", this.source);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.source = t.requireBoolean("Source");
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical aih.a:59-85
		if (containsLiquid(world, clip)) return false;
		fillMaterial(world, clip, 0, 0, 0, 4, 10, 4, true, random, new MiteStrongholdMaterial());
		placeDoor(world, clip, this.door, 1, 7, 0);
		placeDoor(world, clip, MiteStrongholdDoor.A, 1, 1, 4);
		placeRelativeDefault(world, 98, 2, 6, 1, clip);
		placeRelativeDefault(world, 98, 1, 5, 1, clip);
		placeRelativeDefault(world, 44, 1, 6, 1, clip);
		placeRelativeDefault(world, 98, 1, 5, 2, clip);
		placeRelativeDefault(world, 98, 1, 4, 3, clip);
		placeRelativeDefault(world, 44, 1, 5, 3, clip);
		placeRelativeDefault(world, 98, 2, 4, 3, clip);
		placeRelativeDefault(world, 98, 3, 3, 3, clip);
		placeRelativeDefault(world, 44, 3, 4, 3, clip);
		placeRelativeDefault(world, 98, 3, 3, 2, clip);
		placeRelativeDefault(world, 98, 3, 2, 1, clip);
		placeRelativeDefault(world, 44, 3, 3, 1, clip);
		placeRelativeDefault(world, 98, 2, 2, 1, clip);
		placeRelativeDefault(world, 98, 1, 1, 1, clip);
		placeRelativeDefault(world, 44, 1, 2, 1, clip);
		placeRelativeDefault(world, 98, 1, 1, 2, clip);
		placeRelativeDefault(world, 44, 1, 1, 3, clip);
		return true;
	}
}
