package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄铁匠小屋（canonical {@code ajg}，4×6×5；T/C 字段）。 */
public final class MiteVillageSmithy extends MiteVillagePiece {
	private boolean hasChest; // canonical "C"
	private int type;         // canonical "T"

	public MiteVillageSmithy() {
	}

	public MiteVillageSmithy(MiteVillageStartPiece s, int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(s, depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
		this.hasChest = rand.nextBoolean();
		this.type = rand.nextInt(3);
	}

	public static MiteVillageSmithy create(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, 0, 0, 0, 4, 6, 5, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteVillageSmithy(s, depth, rand, bb, dir) : null;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putInt("T", this.type);
		t.putBoolean("C", this.hasChest);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.type = t.requireInt("T");
		this.hasChest = t.requireBoolean("C");
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		if (!prepareGround(world, clip, 6)) return true;
		fill(world, clip, 1, 1, 1, 3, 5, 4, 0, 0, false);
		fill(world, clip, 0, 0, 0, 3, 0, 4, 4, 4, false);
		fill(world, clip, 1, 0, 1, 2, 0, 3, 3, 3, false);
		if (hasChest) fill(world, clip, 1, 4, 1, 2, 4, 3, 17, 17, false);
		else fill(world, clip, 1, 5, 1, 2, 5, 3, 17, 17, false);
		for (int[] p : new int[][] {{1,4,0},{2,4,0},{1,4,4},{2,4,4},{0,4,1},{0,4,2},{0,4,3},{3,4,1},{3,4,2},{3,4,3}}) placeBlock(world, 17, 0, p[0], p[1], p[2], clip);
		fill(world, clip, 0, 1, 0, 0, 3, 0, 17, 17, false);
		fill(world, clip, 3, 1, 0, 3, 3, 0, 17, 17, false);
		fill(world, clip, 0, 1, 4, 0, 3, 4, 17, 17, false);
		fill(world, clip, 3, 1, 4, 3, 3, 4, 17, 17, false);
		fill(world, clip, 0, 1, 1, 0, 3, 3, 5, 5, false);
		fill(world, clip, 3, 1, 1, 3, 3, 3, 5, 5, false);
		fill(world, clip, 1, 1, 0, 2, 3, 0, 5, 5, false);
		fill(world, clip, 1, 1, 4, 2, 3, 4, 5, 5, false);
		placeBlock(world, 102, 0, 0, 2, 2, clip);
		placeBlock(world, 102, 0, 3, 2, 2, clip);
		if (type > 0) {
			placeBlock(world, 85, 0, type, 1, 3, clip);
			placeBlock(world, 72, 0, type, 2, 3, clip);
		}
		placeBlock(world, 0, 0, 1, 1, 0, clip);
		placeBlock(world, 0, 0, 1, 2, 0, clip);
		// ajg:83-88 走门助手：一次放**上下两半**木门（下 meta 含朝向位，上半 = 同 meta|8）。
		int doorMeta = doorMetadata(1);
		placeBlock(world, 64, doorMeta, 1, 1, 0, clip);
		placeBlock(world, 64, doorMeta | 8, 1, 2, 0, clip);
		// 入口台阶是有条件放置：目标位空 且 下方实。
		if (blockAt(world, 1, 0, -1, clip) == 0 && blockAt(world, 1, -1, -1, clip) != 0) {
			placeBlock(world, 67, stairMetadata(3), 1, 0, -1, clip);
		}
		// R196 clearUpward 在后、fillDown 在前（canonical ait.b:602-612 先清列）：本件 clearY=6。
		{
			for (int z = 0; z < 5; z++) {
				for (int x = 0; x < 4; x++) {
					clearUpward(world, x, 6, z, clip);
					fillDown(world, 4, 0, x, -1, z, clip);
				}
			}
		}
		return true;
	}
}
