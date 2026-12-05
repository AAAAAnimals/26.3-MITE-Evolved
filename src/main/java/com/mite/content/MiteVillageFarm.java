package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄单农田（canonical {@code ajb}，7×4×9；CA/CB 作物 id）。 */
public final class MiteVillageFarm extends MiteVillagePiece {
	private int cropA;
	private int cropB;

	public MiteVillageFarm() {
	}

	public MiteVillageFarm(MiteVillageStartPiece s, int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(s, depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
		this.cropA = MiteVillageDualFarm.randomCrop(rand);
		this.cropB = MiteVillageDualFarm.randomCrop(rand);
	}

	public static MiteVillageFarm create(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, 0, 0, 0, 7, 4, 9, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteVillageFarm(s, depth, rand, bb, dir) : null;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putInt("CA", this.cropA);
		t.putInt("CB", this.cropB);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.cropA = t.requireInt("CA");
		this.cropB = t.requireInt("CB");
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		if (!prepareGround(world, clip, 4)) return true;
		fill(world, clip, 0, 1, 0, 6, 4, 8, 0, 0, false);
		fill(world, clip, 1, 0, 1, 2, 0, 7, 60, 60, false);
		fill(world, clip, 4, 0, 1, 5, 0, 7, 60, 60, false);
		fill(world, clip, 0, 0, 0, 0, 0, 8, 17, 17, false);
		fill(world, clip, 6, 0, 0, 6, 0, 8, 17, 17, false);
		fill(world, clip, 1, 0, 0, 5, 0, 0, 17, 17, false);
		fill(world, clip, 1, 0, 8, 5, 0, 8, 17, 17, false);
		for (int z = 1; z <= 7; z++) {
			placeBlock(world, cropA, MiteStructureRandom.range(random, 2, 6), 1, 1, z, clip);
			placeBlock(world, cropA, MiteStructureRandom.range(random, 2, 6), 2, 1, z, clip);
			placeBlock(world, cropB, MiteStructureRandom.range(random, 2, 6), 4, 1, z, clip);
			placeBlock(world, cropB, MiteStructureRandom.range(random, 2, 6), 5, 1, z, clip);
		}
		// ajb:77-81：先清列再向下填**泥土**（aqz.A = 3），不是圆石（4）。
		// R196 clearUpward 在后、fillDown 在前（canonical ait.b:602-612 先清列）：本件 clearY=4。
		{
			for (int z = 0; z < 9; z++) {
				for (int x = 0; x < 7; x++) {
					clearUpward(world, x, 4, z, clip);
					fillDown(world, 3, 0, x, -1, z, clip);
				}
			}
		}
		return true;
	}
}
