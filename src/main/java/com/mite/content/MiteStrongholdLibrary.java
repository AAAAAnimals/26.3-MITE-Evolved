package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：Stronghold 图书馆（canonical {@code aia}，SHLi；Tall 字段；14×11×15 失败回退 14×6×15）。 */
public final class MiteStrongholdLibrary extends MiteStrongholdPiece {
	private boolean tall;

	public MiteStrongholdLibrary() {
	}

	public MiteStrongholdLibrary(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.door = this.randomDoor(rand);
		this.boundingBox = bb;
		this.tall = bb.sizeY() > 6;
	}

	/** canonical {@code aia.a(List,Random,x,y,z,dir,depth):33-43}（先 14×11×15，失败回退 14×6×15）。 */
	public static MiteStrongholdLibrary create(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, -4, -1, 0, 14, 11, 15, dir);
		if (!sizeOk(bb) || MiteStructurePiece.findIntersecting(list, bb) != null) {
			bb = MiteStructureBoundingBox.oriented(x, y, z, -4, -1, 0, 14, 6, 15, dir);
			if (!sizeOk(bb) || MiteStructurePiece.findIntersecting(list, bb) != null) {
				return null;
			}
		}
		return new MiteStrongholdLibrary(depth, rand, bb, dir);
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical aia.a:45-165
		if (containsLiquid(world, clip)) return false;
		int height = this.tall ? 11 : 6;
		fillMaterial(world, clip, 0, 0, 0, 13, height - 1, 14, true, random, new MiteStrongholdMaterial());
		placeDoor(world, clip, this.door, 4, 1, 0);
		fillChance(world, clip, random, 0.07F, 2, 1, 1, 11, 4, 13, 30, 30, false); // aqz.ab web
		for (int z = 1; z <= 13; z++) {
			if ((z - 1) % 4 == 0) {
				fill(world, clip, 1, 1, z, 1, 4, z, 5, 5, false);   // aqz.C planks
				fill(world, clip, 12, 1, z, 12, 4, z, 5, 5, false);
				placeRelativeAdjusted(world, 50, 2, 3, z, 1, clip);
				placeRelativeAdjusted(world, 50, 11, 3, z, 2, clip);
				if (this.tall) {
					fill(world, clip, 1, 6, z, 1, 9, z, 5, 5, false);
					fill(world, clip, 12, 6, z, 12, 9, z, 5, 5, false);
				}
			} else {
				fill(world, clip, 1, 1, z, 1, 4, z, 47, 47, false); // aqz.as bookshelf
				fill(world, clip, 12, 1, z, 12, 4, z, 47, 47, false);
				if (this.tall) {
					fill(world, clip, 1, 6, z, 1, 9, z, 47, 47, false);
					fill(world, clip, 12, 6, z, 12, 9, z, 47, 47, false);
				}
			}
		}
		for (int z = 3; z < 12; z += 2) {
			fill(world, clip, 3, 1, z, 4, 3, z, 47, 47, false);
			fill(world, clip, 6, 1, z, 7, 3, z, 47, 47, false);
			fill(world, clip, 9, 1, z, 10, 3, z, 47, 47, false);
		}
		if (this.tall) {
			fill(world, clip, 1, 5, 1, 3, 5, 13, 5, 5, false);
			fill(world, clip, 10, 5, 1, 12, 5, 13, 5, 5, false);
			fill(world, clip, 4, 5, 1, 9, 5, 2, 5, 5, false);
			fill(world, clip, 4, 5, 12, 9, 5, 13, 5, 5, false);
			placeBlock(world, 5, 0, 9, 5, 11, clip);
			placeBlock(world, 5, 0, 8, 5, 11, clip);
			placeBlock(world, 5, 0, 9, 5, 10, clip);
			fill(world, clip, 3, 6, 2, 3, 6, 12, 85, 85, false); // aqz.be fence
			fill(world, clip, 10, 6, 2, 10, 6, 10, 85, 85, false);
			fill(world, clip, 4, 6, 2, 9, 6, 2, 85, 85, false);
			fill(world, clip, 4, 6, 12, 8, 6, 12, 85, 85, false);
			placeBlock(world, 85, 0, 9, 6, 11, clip);
			placeBlock(world, 85, 0, 8, 6, 11, clip);
			placeBlock(world, 85, 0, 9, 6, 10, clip);
			int ladder = coordBaseMetadata(65, 3); // aqz.aK
			for (int y = 1; y <= 7; y++) placeBlock(world, 65, ladder, 10, y, 13, clip);
			int cx = 7, cz = 7;
			placeBlock(world, 85, 0, cx - 1, 9, cz, clip);
			placeBlock(world, 85, 0, cx, 9, cz, clip);
			placeBlock(world, 85, 0, cx - 1, 8, cz, clip);
			placeBlock(world, 85, 0, cx, 8, cz, clip);
			placeBlock(world, 85, 0, cx - 1, 7, cz, clip);
			placeBlock(world, 85, 0, cx, 7, cz, clip);
			placeBlock(world, 85, 0, cx - 2, 7, cz, clip);
			placeBlock(world, 85, 0, cx + 1, 7, cz, clip);
			placeBlock(world, 85, 0, cx - 1, 7, cz - 1, clip);
			placeBlock(world, 85, 0, cx - 1, 7, cz + 1, clip);
			placeBlock(world, 85, 0, cx, 7, cz - 1, clip);
			placeBlock(world, 85, 0, cx, 7, cz + 1, clip);
			placeBlock(world, 50, 5, cx - 2, 8, cz, clip);
			placeBlock(world, 50, 5, cx + 1, 8, cz, clip);
			placeBlock(world, 50, 5, cx - 1, 8, cz - 1, clip);
			placeBlock(world, 50, 5, cx - 1, 8, cz + 1, clip);
			placeBlock(world, 50, 5, cx, 8, cz - 1, clip);
			placeBlock(world, 50, 5, cx, 8, cz + 1, clip);
		}
		// canonical aia:133：概率数组在本次 place 内只建一次；首箱成功取神器会清零（mk:56-59），
		// 第二箱因此不再命中。数组随本方法结束丢弃，不跨 place/不跨馆持久化。
		float[] chancesOfArtifact = new float[] {0.5F};
		world.strongholdLibraryChest(random, worldX(3, 5), worldY(3), worldZ(3, 5), clip, false, chancesOfArtifact);
		if (this.tall) {
			placeBlock(world, 0, 0, 12, 9, 1, clip);
			world.strongholdLibraryChest(random, worldX(12, 1), worldY(8), worldZ(12, 1), clip, true, chancesOfArtifact);
		}
		return true;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putBoolean("Tall", this.tall);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.tall = t.requireBoolean("Tall");
	}
}
