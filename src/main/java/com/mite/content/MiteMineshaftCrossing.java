package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：矿井交叉口组件（canonical {@code agj}，忠实移植布局与序列化；不含放置）。 */
public final class MiteMineshaftCrossing extends MiteStructurePiece {
	private int direction;
	private boolean twoFloors;

	public MiteMineshaftCrossing() {
	}

	public MiteMineshaftCrossing(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.direction = dir;
		this.boundingBox = bb;
		this.twoFloors = bb.sizeY() > 3;
	}

	/** canonical {@code agj.a(List,Random,x,y,z,dir):30-59}。 */
	public static MiteStructureBoundingBox createBox(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir) {
		MiteStructureBoundingBox bb = new MiteStructureBoundingBox(x, y, z, x, y + 2, z);
		if (rand.nextInt(4) == 0) {
			bb.maxY += 4;
		}
		switch (dir) {
			case 0:
				bb.minX = x - 1;
				bb.maxX = x + 3;
				bb.maxZ = z + 4;
				break;
			case 1:
				bb.minX = x - 4;
				bb.minZ = z - 1;
				bb.maxZ = z + 3;
				break;
			case 2:
				bb.minX = x - 1;
				bb.maxX = x + 3;
				bb.minZ = z - 4;
				break;
			case 3:
				bb.maxX = x + 4;
				bb.minZ = z - 1;
				bb.maxZ = z + 3;
				break;
			default:
				break;
		}
		return MiteStructurePiece.findIntersecting(list, bb) != null ? null : bb;
	}

	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		int depth = this.depth();
		switch (this.direction) {
			case 0:
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX + 1, this.boundingBox.minY, this.boundingBox.maxZ + 1, 0, depth);
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY, this.boundingBox.minZ + 1, 1, depth);
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY, this.boundingBox.minZ + 1, 3, depth);
				break;
			case 1:
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX + 1, this.boundingBox.minY, this.boundingBox.minZ - 1, 2, depth);
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX + 1, this.boundingBox.minY, this.boundingBox.maxZ + 1, 0, depth);
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY, this.boundingBox.minZ + 1, 1, depth);
				break;
			case 2:
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX + 1, this.boundingBox.minY, this.boundingBox.minZ - 1, 2, depth);
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY, this.boundingBox.minZ + 1, 1, depth);
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY, this.boundingBox.minZ + 1, 3, depth);
				break;
			case 3:
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX + 1, this.boundingBox.minY, this.boundingBox.minZ - 1, 2, depth);
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX + 1, this.boundingBox.minY, this.boundingBox.maxZ + 1, 0, depth);
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY, this.boundingBox.minZ + 1, 3, depth);
				break;
			default:
				break;
		}
		if (this.twoFloors) {
			if (rand.nextBoolean()) {
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX + 1, this.boundingBox.minY + 3 + 1, this.boundingBox.minZ - 1, 2, depth);
			}
			if (rand.nextBoolean()) {
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX - 1, this.boundingBox.minY + 3 + 1, this.boundingBox.minZ + 1, 1, depth);
			}
			if (rand.nextBoolean()) {
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.maxX + 1, this.boundingBox.minY + 3 + 1, this.boundingBox.minZ + 1, 3, depth);
			}
			if (rand.nextBoolean()) {
				MiteMineshaftPieces.create(start, list, rand, this.boundingBox.minX + 1, this.boundingBox.minY + 3 + 1, this.boundingBox.maxZ + 1, 0, depth);
			}
		}
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		t.putBoolean("tf", this.twoFloors);
		t.putInt("D", this.direction);
	}

	/** agj.a:105-136。 */
	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		if (touchesLiquid(world, clip)) return false;
		var b = boundingBox;
		if (twoFloors) {
			fillAbsolute(world, clip, b.minX + 1, b.minY, b.minZ, b.maxX - 1, b.minY + 2, b.maxZ, 0, 0, false);
			fillAbsolute(world, clip, b.minX, b.minY, b.minZ + 1, b.maxX, b.minY + 2, b.maxZ - 1, 0, 0, false);
			fillAbsolute(world, clip, b.minX + 1, b.maxY - 2, b.minZ, b.maxX - 1, b.maxY, b.maxZ, 0, 0, false);
			fillAbsolute(world, clip, b.minX, b.maxY - 2, b.minZ + 1, b.maxX, b.maxY, b.maxZ - 1, 0, 0, false);
			fillAbsolute(world, clip, b.minX + 1, b.minY + 3, b.minZ + 1, b.maxX - 1, b.minY + 3, b.maxZ - 1, 0, 0, false);
		} else {
			fillAbsolute(world, clip, b.minX + 1, b.minY, b.minZ, b.maxX - 1, b.maxY, b.maxZ, 0, 0, false);
			fillAbsolute(world, clip, b.minX, b.minY, b.minZ + 1, b.maxX, b.maxY, b.maxZ - 1, 0, 0, false);
		}
		fillAbsolute(world, clip, b.minX + 1, b.minY, b.minZ + 1, b.minX + 1, b.maxY, b.minZ + 1, 5, 0, false);
		fillAbsolute(world, clip, b.minX + 1, b.minY, b.maxZ - 1, b.minX + 1, b.maxY, b.maxZ - 1, 5, 0, false);
		fillAbsolute(world, clip, b.maxX - 1, b.minY, b.minZ + 1, b.maxX - 1, b.maxY, b.minZ + 1, 5, 0, false);
		fillAbsolute(world, clip, b.maxX - 1, b.minY, b.maxZ - 1, b.maxX - 1, b.maxY, b.maxZ - 1, 5, 0, false);
		for (int x = b.minX; x <= b.maxX; x++) for (int z = b.minZ; z <= b.maxZ; z++) {
			if (blockAtAbsolute(world, x, b.minY - 1, z, clip) == 0) placeAbsolute(world, 5, 0, x, b.minY - 1, z, clip);
		}
		return true;
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		this.twoFloors = t.requireBoolean("tf");
		this.direction = t.requireInt("D");
	}
}
