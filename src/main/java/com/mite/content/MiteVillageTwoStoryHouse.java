package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄双层屋（canonical {@code ajl}，9×7×12）。 */
public final class MiteVillageTwoStoryHouse extends MiteVillagePiece {
	public MiteVillageTwoStoryHouse() {
	}

	public MiteVillageTwoStoryHouse(MiteVillageStartPiece s, int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(s, depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
	}

	public static MiteVillageTwoStoryHouse create(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, 0, 0, 0, 9, 7, 12, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteVillageTwoStoryHouse(s, depth, rand, bb, dir) : null;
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
		fill(world, clip, 2, 0, 5, 8, 0, 10, 5, 5, false);
		fill(world, clip, 1, 0, 1, 7, 0, 4, 5, 5, false);
		fill(world, clip, 0, 0, 0, 0, 3, 5, 4, 4, false);
		fill(world, clip, 8, 0, 0, 8, 3, 10, 4, 4, false);
		fill(world, clip, 1, 0, 0, 7, 2, 0, 4, 4, false);
		fill(world, clip, 1, 0, 5, 2, 1, 5, 4, 4, false);
		fill(world, clip, 2, 0, 6, 2, 3, 10, 4, 4, false);
		fill(world, clip, 3, 0, 10, 7, 3, 10, 4, 4, false);
		fill(world, clip, 1, 2, 0, 7, 3, 0, 5, 5, false);
		fill(world, clip, 1, 2, 5, 2, 3, 5, 5, 5, false);
		fill(world, clip, 0, 4, 1, 8, 4, 1, 5, 5, false);
		fill(world, clip, 0, 4, 4, 3, 4, 4, 5, 5, false);
		fill(world, clip, 0, 5, 2, 8, 5, 3, 5, 5, false);
		for (int[] p : new int[][] {{0,4,2},{0,4,3},{8,4,2},{8,4,3},{8,4,4}}) placeBlock(world, 5, 0, p[0], p[1], p[2], clip);
		int edge = stairMetadata(3), inner = stairMetadata(2);
		for (int z = -1; z <= 2; z++) for (int x = 0; x <= 8; x++) {
			placeBlock(world, 53, edge, x, 4 + z, z, clip);
			if ((z > -1 || x <= 1) && (z > 0 || x <= 3) && (z > 1 || x <= 4 || x >= 6)) placeBlock(world, 53, inner, x, 4 + z, 5 - z, clip);
		}
		fill(world, clip, 3, 4, 5, 3, 4, 10, 5, 5, false);
		fill(world, clip, 7, 4, 2, 7, 4, 10, 5, 5, false);
		fill(world, clip, 4, 5, 4, 4, 5, 10, 5, 5, false);
		fill(world, clip, 6, 5, 4, 6, 5, 10, 5, 5, false);
		fill(world, clip, 5, 6, 3, 5, 6, 10, 5, 5, false);
		for (int y = 4; y >= 1; y--) {
			placeBlock(world, 5, 0, y, 2 + y, 7 - y, clip);
			for (int z = 8 - y; z <= 10; z++) placeBlock(world, 53, stairMetadata(0), y, 2 + y, z, clip);
		}
		placeBlock(world, 5, 0, 6, 6, 3, clip);
		placeBlock(world, 5, 0, 7, 5, 4, clip);
		placeBlock(world, 53, stairMetadata(1), 6, 6, 4, clip);
		for (int z = 5; z <= 10; z++) for (int x = 6; x <= 8; x++) placeBlock(world, 53, stairMetadata(1), x, 12 - x, z, clip);
		// ajl:88-111：柱位是 aqz.O（原木 id 17），窗位是 aqz.bv（玻璃板 102），另有 aqz.C（木板 5）两处。
		for (int[] p : new int[][] {{0,2,1},{0,2,4},{8,2,1},{8,2,4},{4,2,0},{6,2,0},
				{8,2,6},{8,2,9},{2,2,6},{2,2,9},{4,4,10},{6,4,10}}) placeBlock(world, 17, 0, p[0], p[1], p[2], clip);
		for (int[] p : new int[][] {{8,2,2},{8,2,3}}) placeBlock(world, 102, 0, p[0], p[1], p[2], clip);
		for (int[] p : new int[][] {{0,2,2},{0,2,3},{5,2,0},{8,2,7},{8,2,8},{2,2,7},{2,2,8},{5,4,10}}) placeBlock(world, 102, 0, p[0], p[1], p[2], clip);
		for (int[] p : new int[][] {{8,2,5},{5,5,10}}) placeBlock(world, 5, 0, p[0], p[1], p[2], clip);
		placeBlock(world, 0, 0, 2, 1, 0, clip); placeBlock(world, 0, 0, 2, 2, 0, clip);
		placeRelativeAdjusted(world, 50, 2, 3, 1, 4, clip); // ajl:114（墙火把 meta 4，本屋 canonical 确有）
		// ajl:115：真实门助手 ait.a(world,bb,rand,x,y,z,c(aJ,1)) → xk.a(690-696)，一次写上下两半。
		placeVillageDoor(world, clip, 2, 1, 0, doorMetadata(1));
		// ajl:116：门外 z=-1 的 3×3 场地清空（x1..3, y0..2），防树/草堵门口。
		fill(world, clip, 1, 0, -1, 3, 2, -1, 0, 0, false);
		// ajl:117-119：门下方一格为空气且其下实心时才放石楼梯 aM(67)。
		if (blockAt(world, 2, 0, -1, clip) == 0 && blockAt(world, 2, -1, -1, clip) != 0) {
			placeBlock(world, 67, stairMetadata(3), 2, 0, -1, clip);
		}
		// R196 clearUpward 在后、fillDown 在前（canonical ait.b:602-612 先清列）：本件 clearY=7。
		{
			for (int z = 0; z < 5; z++) {
				for (int x = 0; x < 9; x++) {
					clearUpward(world, x, 7, z, clip);
					fillDown(world, 4, 0, x, -1, z, clip);
				}
			}
		}
		for (int z = 5; z < 11; z++) {
			for (int x = 2; x < 9; x++) {
				clearUpward(world, x, 7, z, clip);
				fillDown(world, 4, 0, x, -1, z, clip);
			}
		}
		return true;
	}
}
