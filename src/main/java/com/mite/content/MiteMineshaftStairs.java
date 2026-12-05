package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：矿井楼梯组件（canonical {@code agl}，忠实移植布局与序列化；不含放置）。 */
public final class MiteMineshaftStairs extends MiteStructurePiece {
	public MiteMineshaftStairs() {
	}

	public MiteMineshaftStairs(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
	}

	/** canonical {@code agl.a(List,Random,x,y,z,dir):22-43}。 */
	public static MiteStructureBoundingBox createBox(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir) {
		MiteStructureBoundingBox bb = new MiteStructureBoundingBox(x, y - 5, z, x, y + 2, z);
		switch (dir) {
			case 0:
				bb.maxX = x + 2;
				bb.maxZ = z + 8;
				break;
			case 1:
				bb.minX = x - 8;
				bb.maxZ = z + 2;
				break;
			case 2:
				bb.maxX = x + 2;
				bb.minZ = z - 8;
				break;
			case 3:
				bb.maxX = x + 8;
				bb.maxZ = z + 2;
				break;
			default:
				break;
		}
		return MiteStructurePiece.findIntersecting(list, bb) != null ? null : bb;
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		int depth = this.depth();
		switch (this.coordBaseMode) {
			case 0:
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX, this.boundingBox.minY, this.boundingBox.maxZ + 1, 0, depth);
				break;
			case 1:
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY, this.boundingBox.minZ, 1, depth);
				break;
			case 2:
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX, this.boundingBox.minY, this.boundingBox.minZ - 1, 2, depth);
				break;
			case 3:
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY, this.boundingBox.minZ, 3, depth);
				break;
			default:
				break;
		}
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
	}

	/** agl.a:64-76。 */
	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		if (touchesLiquid(world, clip)) return false;
		fill(world, clip, 0, 5, 0, 2, 7, 1, 0, 0, false);
		fill(world, clip, 0, 0, 7, 2, 2, 8, 0, 0, false);
		for (int i = 0; i < 5; i++) fill(world, clip, 0, 5 - i - (i < 4 ? 1 : 0), 2 + i, 2, 7 - i, 2 + i, 0, 0, false);
		return true;
	}

	@Override
	protected void readFields(MiteStructureTag t) {
	}
}
