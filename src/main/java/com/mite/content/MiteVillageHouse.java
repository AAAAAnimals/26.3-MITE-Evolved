package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄门房/园圃屋（canonical {@code aje}，9×7×11）。 */
public final class MiteVillageHouse extends MiteVillagePiece {
	public MiteVillageHouse() {
	}

	public MiteVillageHouse(MiteVillageStartPiece s, int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(s, depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
	}

	public static MiteVillageHouse create(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, 0, 0, 0, 9, 7, 11, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteVillageHouse(s, depth, rand, bb, dir) : null;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		if (!prepareGround(world, clip, 7)) return true;
		fill(world, clip, 1, 1, 1, 7, 4, 4, 0, 0, false);
		fill(world, clip, 2, 1, 6, 8, 4, 10, 0, 0, false);
		fill(world, clip, 2, 0, 6, 8, 0, 10, 3, 3, false);
		placeBlock(world, 4, 0, 6, 0, 6, clip);
		fill(world, clip, 2, 1, 6, 2, 1, 10, 85, 85, false);
		fill(world, clip, 8, 1, 6, 8, 1, 10, 85, 85, false);
		fill(world, clip, 3, 1, 10, 7, 1, 10, 85, 85, false);
		fill(world, clip, 1, 0, 1, 7, 0, 4, 5, 5, false);
		fill(world, clip, 0, 0, 0, 0, 3, 5, 4, 4, false);
		fill(world, clip, 8, 0, 0, 8, 3, 5, 4, 4, false);
		fill(world, clip, 1, 0, 0, 7, 1, 0, 4, 4, false);
		fill(world, clip, 1, 0, 5, 7, 1, 5, 4, 4, false);
		fill(world, clip, 1, 2, 0, 7, 3, 0, 5, 5, false);
		fill(world, clip, 1, 2, 5, 7, 3, 5, 5, 5, false);
		fill(world, clip, 0, 4, 1, 8, 4, 1, 5, 5, false);
		fill(world, clip, 0, 4, 4, 8, 4, 4, 5, 5, false);
		fill(world, clip, 0, 5, 2, 8, 5, 3, 5, 5, false);
		for (int[] p : new int[][] {{0,4,2},{0,4,3},{8,4,2},{8,4,3}}) placeBlock(world, 5, 0, p[0], p[1], p[2], clip);
		for (int z = -1; z <= 2; z++) for (int x = 0; x <= 8; x++) {
			placeBlock(world, 53, stairMetadata(3), x, 4 + z, z, clip);
			placeBlock(world, 53, stairMetadata(2), x, 4 + z, 5 - z, clip);
		}
		// aje:61-64 aqz.O（原木，id 17）—— 不是玻璃（原 20）
		for (int[] p : new int[][] {{0,2,1},{0,2,4},{8,2,1},{8,2,4}}) placeBlock(world, 17, 0, p[0], p[1], p[2], clip);
		for (int[] p : new int[][] {{0,2,2},{0,2,3},{8,2,2},{8,2,3},{2,2,5},{3,2,5},{5,2,0},{6,2,5}}) placeBlock(world, 102, 0, p[0], p[1], p[2], clip);
		placeBlock(world, 85, 0, 2, 1, 3, clip);
		placeBlock(world, 72, 0, 2, 2, 3, clip); // aje:73-74: fence(85) + pressure plate aqz.aR(id 72), not glass
		placeBlock(world, 5, 0, 1, 1, 4, clip);
		placeBlock(world, 53, stairMetadata(3), 2, 1, 4, clip);
		placeBlock(world, 53, stairMetadata(1), 1, 1, 3, clip);
		fill(world, clip, 5, 0, 1, 7, 0, 3, 43, 43, false);
		placeBlock(world, 43, 0, 6, 1, 1, clip);
		placeBlock(world, 43, 0, 6, 1, 2, clip);
		placeBlock(world, 0, 0, 2, 1, 0, clip);
		placeBlock(world, 0, 0, 2, 2, 0, clip);
		placeRelativeAdjusted(world, 50, 2, 3, 1, 4, clip); // aje:83（墙火把 meta 4）
		placeVillageDoor(world, clip, 2, 1, 0, doorMetadata(1));
		if (blockAt(world, 2, 0, -1, clip) == 0 && blockAt(world, 2, -1, -1, clip) != 0) {
			placeBlock(world, 67, stairMetadata(3), 2, 0, -1, clip);
		}
		placeBlock(world, 0, 0, 6, 1, 5, clip);
		placeBlock(world, 0, 0, 6, 2, 5, clip);
		placeRelativeAdjusted(world, 50, 6, 3, 4, 3, clip); // aje:91（墙火把 meta 3）
		placeVillageDoor(world, clip, 6, 1, 5, doorMetadata(1));
		// R196 clearUpward 在后、fillDown 在前（canonical ait.b:602-612 先清列）：本件 clearY=7。
		{
			for (int z = 0; z < 5; z++) {
				for (int x = 0; x < 9; x++) {
					clearUpward(world, x, 7, z, clip);
					fillDown(world, 4, 0, x, -1, z, clip);
				}
			}
		}
		return true;
	}
}
