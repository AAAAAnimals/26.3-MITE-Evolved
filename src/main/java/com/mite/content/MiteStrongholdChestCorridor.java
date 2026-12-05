package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：Stronghold 宝箱走廊（canonical {@code ahw}，SHCC；5×5×7；Chest 字段）。 */
public final class MiteStrongholdChestCorridor extends MiteStrongholdPiece {
	private boolean chest;

	public MiteStrongholdChestCorridor() {
	}

	public MiteStrongholdChestCorridor(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.door = this.randomDoor(rand);
		this.boundingBox = bb;
	}

	public static MiteStrongholdChestCorridor create(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, -1, -1, 0, 5, 5, 7, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteStrongholdChestCorridor(depth, rand, bb, dir) : null;
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		this.connectA((MiteStrongholdStartPiece) start, list, rand, 1, 1);
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putBoolean("Chest", this.chest);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.chest = t.requireBoolean("Chest");
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical ahw.a:87-128
		if (containsLiquid(world, clip)) return false;
		fillMaterial(world, clip, 0, 0, 0, 4, 4, 6, true, random, new MiteStrongholdMaterial());
		placeDoor(world, clip, this.door, 1, 1, 0);
		placeDoor(world, clip, MiteStrongholdDoor.A, 1, 1, 6);
		fill(world, clip, 3, 1, 2, 3, 1, 4, 98, 98, false);
		placeBlock(world, 44, 5, 3, 1, 1, clip);
		placeBlock(world, 44, 5, 3, 1, 5, clip);
		placeBlock(world, 44, 5, 3, 2, 2, clip);
		placeBlock(world, 44, 5, 3, 2, 4, clip);
		for (int i = 2; i <= 4; i++) placeBlock(world, 44, 5, 2, 1, i, clip);
		if (!this.chest) {
			int wy = worldY(2), wx = worldX(3, 3), wz = worldZ(3, 3);
			if (clip.contains(wx, wy, wz)) {
				this.chest = true;
				world.strongholdCorridorChest(random, wx, wy, wz, clip);
			}
		}
		return true;
	}
}
