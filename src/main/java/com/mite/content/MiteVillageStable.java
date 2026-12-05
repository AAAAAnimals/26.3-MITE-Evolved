package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄马厩/塔（canonical {@code ajh}，5×12×9）。 */
public final class MiteVillageStable extends MiteVillagePiece {
	public MiteVillageStable() {
	}

	public MiteVillageStable(MiteVillageStartPiece s, int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(s, depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
	}

	public static MiteVillageStable create(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, 0, 0, 0, 5, 12, 9, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteVillageStable(s, depth, rand, bb, dir) : null;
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
		if (!prepareGround(world, clip, 12)) return true;
		fill(world, clip, 1, 1, 1, 3, 3, 7, 0, 0, false);
		fill(world, clip, 1, 5, 1, 3, 9, 3, 0, 0, false);
		fill(world, clip, 1, 0, 0, 3, 0, 8, 4, 4, false);
		fill(world, clip, 1, 1, 0, 3, 10, 0, 4, 4, false);
		fill(world, clip, 0, 1, 1, 0, 10, 3, 4, 4, false);
		fill(world, clip, 4, 1, 1, 4, 10, 3, 4, 4, false);
		fill(world, clip, 0, 0, 4, 0, 4, 7, 4, 4, false);
		fill(world, clip, 4, 0, 4, 4, 4, 7, 4, 4, false);
		fill(world, clip, 1, 1, 8, 3, 4, 8, 4, 4, false);
		fill(world, clip, 1, 5, 4, 3, 10, 4, 4, 4, false);
		fill(world, clip, 1, 5, 5, 3, 5, 7, 4, 4, false);
		fill(world, clip, 0, 9, 0, 4, 9, 4, 4, 4, false);
		fill(world, clip, 0, 4, 0, 4, 4, 4, 4, 4, false);
		for (int[] p : new int[][] {{0,11,2},{4,11,2},{2,11,0},{2,11,4},{1,1,6},{1,1,7},{2,1,7},{3,1,6},{3,1,7}}) placeBlock(world, 4, 0, p[0], p[1], p[2], clip);
		for (int[] p : new int[][] {{1,1,5},{2,1,6},{3,1,5},{1,2,7},{3,2,7}}) placeBlock(world, 67, stairMetadata(p[2] == 7 ? (p[0] == 1 ? 1 : 0) : 3), p[0], p[1], p[2], clip);
		// ajh:57-71：十五格玻璃板，逐格与 canonical 同序（原实现的 (0,2,6)/(4,2,6) 两格是错位，
		// 且漏了高侧窗 (0/4,6/2)、(0/4,7/2) 与后塔窗 (2,6,4)/(2,7,4)——A01-023）。
		for (int[] p : new int[][] {{0,2,2},{0,3,2},{4,2,2},{4,3,2},{0,6,2},{0,7,2},{4,6,2},{4,7,2},{2,6,0},{2,7,0},{2,6,4},{2,7,4},{0,3,6},{4,3,6},{2,3,8}}) placeBlock(world, 102, 0, p[0], p[1], p[2], clip);
		// ajh:72-75：四处墙火把各有朝向（meta 3/1/2/4），不能都按站立火把（meta 0）放
		placeRelativeAdjusted(world, 50, 2, 4, 7, 3, clip);
		placeRelativeAdjusted(world, 50, 1, 4, 6, 1, clip);
		placeRelativeAdjusted(world, 50, 3, 4, 6, 2, clip);
		placeRelativeAdjusted(world, 50, 2, 4, 5, 4, clip);
		int ladder = ladderMetadata(4);
		for (int y = 1; y <= 9; y++) placeBlock(world, 65, ladder, 3, y, 3, clip);
		// ajh:82-83：门洞 (2,1,0)/(2,2,0) 清空气（防地形堵门）。
		placeBlock(world, 0, 0, 2, 1, 0, clip); placeBlock(world, 0, 0, 2, 2, 0, clip);
		// ajh:84：真实门助手 ait.a(world,bb,rand,x,y,z,c(aJ,1)) → xk.a(690-696)，一次写上下两半。
		// （A01-022：旧实现此处多放了一根火把 50@（2,3,1），canonical ajh 无该火把——ajh:72-75 只有四根，
		//   ajl:114 的 (2,3,1) 属双层屋，不属马厩，故删除。）
		placeVillageDoor(world, clip, 2, 1, 0, doorMetadata(1));
		// ajh:85-87：门下方一格为空气且其下实心时才放石楼梯 aM(67)。
		if (blockAt(world, 2, 0, -1, clip) == 0 && blockAt(world, 2, -1, -1, clip) != 0) {
			placeBlock(world, 67, stairMetadata(3), 2, 0, -1, clip);
		}
		// R196 clearUpward 在后、fillDown 在前（canonical ait.b:602-612 先清列）：本件 clearY=12。
		{
			for (int z = 0; z < 9; z++) {
				for (int x = 0; x < 5; x++) {
					clearUpward(world, x, 12, z, clip);
					fillDown(world, 4, 0, x, -1, z, clip);
				}
			}
		}
		return true;
	}
}
