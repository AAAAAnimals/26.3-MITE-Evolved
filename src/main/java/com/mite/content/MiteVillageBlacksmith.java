package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄铁匠铺（canonical {@code aiz}，9×9×6）。 */
public final class MiteVillageBlacksmith extends MiteVillagePiece {
	public MiteVillageBlacksmith() {
	}

	public MiteVillageBlacksmith(MiteVillageStartPiece s, int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(s, depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
	}

	public static MiteVillageBlacksmith create(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, 0, 0, 0, 9, 9, 6, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteVillageBlacksmith(s, depth, rand, bb, dir) : null;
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
		if (!prepareGround(world, clip, 9)) return true;
		fill(world, clip, 1, 1, 1, 7, 5, 4, 0, 0, false);
		fill(world, clip, 0, 0, 0, 8, 0, 5, 4, 4, false);
		fill(world, clip, 0, 5, 0, 8, 5, 5, 4, 4, false);
		fill(world, clip, 0, 6, 1, 8, 6, 4, 4, 4, false);
		fill(world, clip, 0, 7, 2, 8, 7, 3, 4, 4, false);
		int edge = stairMetadata(3), inner = stairMetadata(2);
		for (int z = -1; z <= 2; z++) for (int x = 0; x <= 8; x++) {
			placeBlock(world, 53, edge, x, 6 + z, z, clip);
			placeBlock(world, 53, inner, x, 6 + z, 5 - z, clip);
		}
		fill(world, clip, 0, 1, 0, 0, 1, 5, 4, 4, false);
		fill(world, clip, 1, 1, 5, 8, 1, 5, 4, 4, false);
		fill(world, clip, 8, 1, 0, 8, 1, 4, 4, 4, false);
		fill(world, clip, 2, 1, 0, 7, 1, 0, 4, 4, false);
		fill(world, clip, 0, 2, 0, 0, 4, 0, 4, 4, false);
		fill(world, clip, 0, 2, 5, 0, 4, 5, 4, 4, false);
		fill(world, clip, 8, 2, 5, 8, 4, 5, 4, 4, false);
		fill(world, clip, 8, 2, 0, 8, 4, 0, 4, 4, false);
		fill(world, clip, 0, 2, 1, 0, 4, 4, 5, 5, false);
		fill(world, clip, 1, 2, 5, 7, 4, 5, 5, 5, false);
		fill(world, clip, 8, 2, 1, 8, 4, 4, 5, 5, false);
		fill(world, clip, 1, 2, 0, 7, 4, 0, 5, 5, false);
		for (int[] p : new int[][] {{4,2,0},{5,2,0},{6,2,0},{4,3,0},{5,3,0},{6,3,0},{0,2,2},{0,2,3},{0,3,2},{0,3,3},{8,2,2},{8,2,3},{8,3,2},{8,3,3},{2,2,5},{3,2,5},{5,2,5},{6,2,5}}) placeBlock(world, 102, 0, p[0], p[1], p[2], clip);
		fill(world, clip, 1, 4, 1, 7, 4, 1, 5, 5, false);
		fill(world, clip, 1, 4, 4, 7, 4, 4, 5, 5, false);
		fill(world, clip, 1, 3, 4, 7, 3, 4, 47, 47, false);
		placeBlock(world, 5, 0, 7, 1, 4, clip);
		placeBlock(world, 53, stairMetadata(0), 7, 1, 3, clip);
		for (int x = 3; x <= 6; x++) placeBlock(world, 53, stairMetadata(3), x, 1, 4, clip);
		placeBlock(world, 85, 0, 6, 1, 3, clip); placeBlock(world, 72, 0, 6, 2, 3, clip);
		placeBlock(world, 85, 0, 4, 1, 3, clip); placeBlock(world, 72, 0, 4, 2, 3, clip);
		placeBlock(world, 58, 0, 7, 1, 1, clip);
		// aiz:90-91：先把门洞 (1,1,0)/(1,2,0) 清成空气（防地形堵门）。
		placeBlock(world, 0, 0, 1, 1, 0, clip); placeBlock(world, 0, 0, 1, 2, 0, clip);
		// aiz:92：走真实门助手 ait.a(world,bb,rand,x,y,z,c(aJ,1)) → xk.a(690-696)，一次写上下两半。
		// （A01-022：旧实现此处多放了一根入口火把 50@（1,3,1），canonical aiz 无该火把，已删除。）
		placeVillageDoor(world, clip, 1, 1, 0, doorMetadata(1));
		// aiz:93-95：入口台阶有条件——门下方一格为空气且其下为实心才放石楼梯 aM(67)。
		if (blockAt(world, 1, 0, -1, clip) == 0 && blockAt(world, 1, -1, -1, clip) != 0) {
			placeBlock(world, 67, stairMetadata(3), 1, 0, -1, clip);
		}
		// aiz:97-102：逐列先 clearUpward(y=9) 清上方，再 fillDown(B=4) 补 -1 以下地基（canonical 同格内此顺序）。
		for (int z = 0; z < 6; z++) for (int x = 0; x < 9; x++) {
			clearUpward(world, x, 9, z, clip);
			fillDown(world, 4, 0, x, -1, z, clip);
		}
		return true;
	}
}
