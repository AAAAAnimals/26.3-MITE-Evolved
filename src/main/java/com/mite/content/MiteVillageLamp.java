package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄路灯（canonical {@code ajc}，3×4×2；加权失败回退件）。 */
public final class MiteVillageLamp extends MiteVillagePiece {
	public MiteVillageLamp() {
	}

	public MiteVillageLamp(MiteVillageStartPiece s, int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(s, depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
	}

	/** canonical {@code ajc.a(ajj,List,Random,x,y,z,dir):14-17}。 */
	public static MiteStructureBoundingBox createBox(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, 0, 0, 0, 3, 4, 2, dir);
		return MiteStructurePiece.findIntersecting(list, bb) != null ? null : bb;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
	}

	/** R196 ajc.a(abw,Random,agf):20-39; pure lamp block placement. */
	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// ajc:20-28：先求平均地面并把包围盒下移（同族 Store/House/Smithy 一致）。
		if (!prepareGround(world, clip, 4)) return true;
		fill(world, clip, 0, 0, 0, 2, 3, 1, 0, 0, false);
		placeBlock(world, 85, 0, 1, 0, 0, clip);
		placeBlock(world, 85, 0, 1, 1, 0, clip);
		placeBlock(world, 85, 0, 1, 2, 0, clip);
		// ajc:34 灯罩是黑羊毛 35:15（不是发光石）。
		placeBlock(world, 35, 15, 1, 3, 0, clip);
		// ajc:35-38 四支火把经 placeBlockRelativeWithAdjustedMetadata（meta 随坐标基旋转）。
		placeRelativeAdjusted(world, 50, 0, 3, 0, 2, clip);
		placeRelativeAdjusted(world, 50, 1, 3, 1, 4, clip);
		placeRelativeAdjusted(world, 50, 2, 3, 0, 1, clip);
		placeRelativeAdjusted(world, 50, 1, 3, -1, 3, clip);
		return true;
	}
}
