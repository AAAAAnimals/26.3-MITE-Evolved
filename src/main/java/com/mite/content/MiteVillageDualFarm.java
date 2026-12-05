package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄双农田（canonical {@code aja}，13×4×9；CA..CD 四种作物 id）。 */
public final class MiteVillageDualFarm extends MiteVillagePiece {
	private int cropA;
	private int cropB;
	private int cropC;
	private int cropD;

	public MiteVillageDualFarm() {
	}

	public MiteVillageDualFarm(MiteVillageStartPiece s, int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(s, depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
		this.cropA = randomCrop(rand);
		this.cropB = randomCrop(rand);
		this.cropC = randomCrop(rand);
		this.cropD = randomCrop(rand);
	}

	public static MiteVillageDualFarm create(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, 0, 0, 0, 13, 4, 9, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteVillageDualFarm(s, depth, rand, bb, dir) : null;
	}

	/** canonical {@code aja.a(Random):41-52}（aqz 数字 id：cropsDead=235/carrotDead=236/potatoDead=237/onionsDead=238）。 */
	protected static int randomCrop(Random rand) {
		switch (rand.nextInt(6)) {
			case 0:
				return 236;
			case 1:
				return 237;
			case 2:
				return 238;
			default:
				return 235;
		}
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putInt("CA", this.cropA);
		t.putInt("CB", this.cropB);
		t.putInt("CC", this.cropC);
		t.putInt("CD", this.cropD);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.cropA = t.requireInt("CA");
		this.cropB = t.requireInt("CB");
		this.cropC = t.requireInt("CC");
		this.cropD = t.requireInt("CD");
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		if (!prepareGround(world, clip, 4)) return true;
		fill(world, clip, 0, 1, 0, 12, 4, 8, 0, 0, false);
		for (int x : new int[] {1,4,7,10}) fill(world, clip, x, 0, 1, x + 1, 0, 7, 60, 60, false);
		for (int x : new int[] {0,6,12}) fill(world, clip, x, 0, 0, x, 0, 8, 17, 17, false);
		fill(world, clip, 1, 0, 0, 11, 0, 0, 17, 17, false);
		fill(world, clip, 1, 0, 8, 11, 0, 8, 17, 17, false);
		for (int z = 1; z <= 7; z++) {
			placeBlock(world, cropA, MiteStructureRandom.range(random, 2, 6), 1, 1, z, clip);
			placeBlock(world, cropA, MiteStructureRandom.range(random, 2, 6), 2, 1, z, clip);
			placeBlock(world, cropB, MiteStructureRandom.range(random, 2, 6), 4, 1, z, clip);
			placeBlock(world, cropB, MiteStructureRandom.range(random, 2, 6), 5, 1, z, clip);
			placeBlock(world, cropC, MiteStructureRandom.range(random, 2, 6), 7, 1, z, clip);
			placeBlock(world, cropC, MiteStructureRandom.range(random, 2, 6), 8, 1, z, clip);
			placeBlock(world, cropD, MiteStructureRandom.range(random, 2, 6), 10, 1, z, clip);
			placeBlock(world, cropD, MiteStructureRandom.range(random, 2, 6), 11, 1, z, clip);
		}
		// R196 clearUpward 在后、fillDown 在前（canonical ait.b:602-612 先清列）：本件 clearY=4。
		{
			for (int z = 0; z < 9; z++) {
				for (int x = 0; x < 13; x++) {
					clearUpward(world, x, 4, z, clip);
					fillDown(world, 3, 0, x, -1, z, clip);
				}
			}
		}
		return true;
	}
}
