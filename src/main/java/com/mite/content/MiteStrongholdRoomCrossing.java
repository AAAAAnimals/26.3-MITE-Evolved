package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：Stronghold 房间交叉（canonical {@code aif}，SHRC；11×7×11；Type=nextInt(5)）。 */
public final class MiteStrongholdRoomCrossing extends MiteStrongholdPiece {
	private int type;

	public MiteStrongholdRoomCrossing() {
	}

	public MiteStrongholdRoomCrossing(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.door = this.randomDoor(rand);
		this.boundingBox = bb;
		this.type = rand.nextInt(5);
	}

	public static MiteStrongholdRoomCrossing create(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, -4, -1, 0, 11, 7, 11, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteStrongholdRoomCrossing(depth, rand, bb, dir) : null;
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		MiteStrongholdStartPiece s = (MiteStrongholdStartPiece) start;
		this.connectA(s, list, rand, 4, 1);
		this.connectB(s, list, rand, 1, 4);
		this.connectC(s, list, rand, 1, 4);
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putInt("Type", this.type);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.type = t.requireInt("Type");
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical aif.a:52-153
		if (containsLiquid(world, clip)) return false;
		fillMaterial(world, clip, 0, 0, 0, 10, 6, 10, true, random, new MiteStrongholdMaterial());
		placeDoor(world, clip, this.door, 4, 1, 0);
		fill(world, clip, 4, 1, 10, 6, 3, 10, 0, 0, false);
		fill(world, clip, 0, 1, 4, 0, 3, 6, 0, 0, false);
		fill(world, clip, 10, 1, 4, 10, 3, 6, 0, 0, false);
		switch (this.type) {
			case 0 -> {
				placeRelativeDefault(world, 98, 5, 1, 5, clip);
				placeRelativeDefault(world, 98, 5, 2, 5, clip);
				placeRelativeDefault(world, 98, 5, 3, 5, clip);
				placeRelativeAdjusted(world, 50, 4, 3, 5, 2, clip);
				placeRelativeAdjusted(world, 50, 6, 3, 5, 1, clip);
				placeRelativeAdjusted(world, 50, 5, 3, 4, 3, clip);
				placeRelativeAdjusted(world, 50, 5, 3, 6, 4, clip);
				placeRelativeDefault(world, 44, 4, 1, 4, clip);
				placeRelativeDefault(world, 44, 4, 1, 5, clip);
				placeRelativeDefault(world, 44, 4, 1, 6, clip);
				placeRelativeDefault(world, 44, 6, 1, 4, clip);
				placeRelativeDefault(world, 44, 6, 1, 5, clip);
				placeRelativeDefault(world, 44, 6, 1, 6, clip);
				placeRelativeDefault(world, 44, 5, 1, 4, clip);
				placeRelativeDefault(world, 44, 5, 1, 6, clip);
			}
			case 1 -> {
				for (int i = 0; i < 5; i++) {
					placeRelativeDefault(world, 98, 3, 1, 3 + i, clip);
					placeRelativeDefault(world, 98, 7, 1, 3 + i, clip);
					placeRelativeDefault(world, 98, 3 + i, 1, 3, clip);
					placeRelativeDefault(world, 98, 3 + i, 1, 7, clip);
				}
				placeRelativeDefault(world, 98, 5, 1, 5, clip);
				placeRelativeDefault(world, 98, 5, 2, 5, clip);
				placeRelativeDefault(world, 98, 5, 3, 5, clip);
				placeRelativeDefault(world, 8, 5, 4, 5, clip); // aqz.F water
			}
			case 2 -> {
				for (int i = 1; i <= 9; i++) {
					placeRelativeDefault(world, 4, 1, 3, i, clip);
					placeRelativeDefault(world, 4, 9, 3, i, clip);
				}
				for (int i = 1; i <= 9; i++) {
					placeRelativeDefault(world, 4, i, 3, 1, clip);
					placeRelativeDefault(world, 4, i, 3, 9, clip);
				}
				placeRelativeDefault(world, 4, 5, 1, 4, clip);
				placeRelativeDefault(world, 4, 5, 1, 6, clip);
				placeRelativeDefault(world, 4, 5, 3, 4, clip);
				placeRelativeDefault(world, 4, 5, 3, 6, clip);
				placeRelativeDefault(world, 4, 4, 1, 5, clip);
				placeRelativeDefault(world, 4, 6, 1, 5, clip);
				placeRelativeDefault(world, 4, 4, 3, 5, clip);
				placeRelativeDefault(world, 4, 6, 3, 5, clip);
				for (int y = 1; y <= 3; y++) {
					placeRelativeDefault(world, 4, 4, y, 4, clip);
					placeRelativeDefault(world, 4, 6, y, 4, clip);
					placeRelativeDefault(world, 4, 4, y, 6, clip);
					placeRelativeDefault(world, 4, 6, y, 6, clip);
				}
				placeRelativeDefault(world, 50, 5, 3, 5, clip);
				for (int z = 2; z <= 8; z++) {
					placeRelativeDefault(world, 5, 2, 3, z, clip);
					placeRelativeDefault(world, 5, 3, 3, z, clip);
					if (z <= 3 || z >= 7) {
						placeRelativeDefault(world, 5, 4, 3, z, clip);
						placeRelativeDefault(world, 5, 5, 3, z, clip);
						placeRelativeDefault(world, 5, 6, 3, z, clip);
					}
					placeRelativeDefault(world, 5, 7, 3, z, clip);
					placeRelativeDefault(world, 5, 8, 3, z, clip);
				}
				int ladder = ladderMetadata(4);
				placeRelativeAdjusted(world, 65, 9, 1, 3, 4, clip);
				placeRelativeAdjusted(world, 65, 9, 2, 3, 4, clip);
				placeRelativeAdjusted(world, 65, 9, 3, 3, 4, clip);
				// aif:138-150 chest (id54, SOUTH); book then rolls are drawn inside the adapter.
				world.strongholdChest(random, worldX(3, 8), worldY(4), worldZ(3, 8), clip);
			}
			default -> { }
		}
		return true;
	}
}
