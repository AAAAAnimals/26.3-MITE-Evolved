package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：Stronghold 末地传送门房（canonical {@code aic}，SHPR；11×8×16；layout 回填起点 portal 引用）。 */
public final class MiteStrongholdPortalRoom extends MiteStrongholdPiece {
	private boolean mob;

	public MiteStrongholdPortalRoom() {
	}

	public MiteStrongholdPortalRoom(int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
	}

	public static MiteStrongholdPortalRoom create(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, -4, -1, 0, 11, 8, 16, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteStrongholdPortalRoom(depth, rand, bb, dir) : null;
	}

	/** canonical {@code aic:29-32}：将本 portal 回填到 start 件（重试条件的关键）。 */
	@Override
	public void layout(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand) {
		if (start != null) {
			((MiteStrongholdStartPiece) start).portal = this;
		}
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		// canonical aic.a:40-127
		MiteStrongholdMaterial material = new MiteStrongholdMaterial();
		fillMaterial(world, clip, 0, 0, 0, 10, 7, 15, false, random, material);
		placeDoor(world, clip, MiteStrongholdDoor.C, 4, 1, 0);
		fillMaterial(world, clip, 1, 6, 1, 1, 6, 14, false, random, material);
		fillMaterial(world, clip, 9, 6, 1, 9, 6, 14, false, random, material);
		fillMaterial(world, clip, 2, 6, 1, 8, 6, 2, false, random, material);
		fillMaterial(world, clip, 2, 6, 14, 8, 6, 14, false, random, material);
		fillMaterial(world, clip, 1, 1, 1, 2, 1, 4, false, random, material);
		fillMaterial(world, clip, 8, 1, 1, 9, 1, 4, false, random, material);
		fill(world, clip, 1, 1, 1, 1, 1, 3, 10, 10, false); // aqz.H lava_flow
		fill(world, clip, 9, 1, 1, 9, 1, 3, 10, 10, false);
		fillMaterial(world, clip, 3, 1, 8, 7, 1, 12, false, random, material);
		fill(world, clip, 4, 1, 9, 6, 1, 11, 10, 10, false);
		for (int z = 3; z < 14; z += 2) {
			fill(world, clip, 0, 3, z, 0, 4, z, 101, 101, false); // aqz.bu iron bars
			fill(world, clip, 10, 3, z, 10, 4, z, 101, 101, false);
		}
		for (int x = 2; x < 9; x += 2) {
			fill(world, clip, x, 3, 15, x, 4, 15, 101, 101, false);
		}
		int stair = coordBaseMetadata(109, 3); // aqz.bC stone brick stairs
		fillMaterial(world, clip, 4, 1, 5, 6, 1, 7, false, random, material);
		fillMaterial(world, clip, 4, 2, 6, 6, 2, 7, false, random, material);
		fillMaterial(world, clip, 4, 3, 7, 6, 3, 7, false, random, material);
		for (int x = 4; x <= 6; x++) {
			placeBlock(world, 109, stair, x, 1, 4, clip);
			placeBlock(world, 109, stair, x, 2, 5, clip);
			placeBlock(world, 109, stair, x, 3, 6, clip);
		}
		byte frameNorth = 2, frameSouth = 0, frameWest = 3, frameEast = 1;
		switch (this.coordBaseMode) {
			case 0 -> { frameNorth = 0; frameSouth = 2; }
			case 1 -> { frameNorth = 1; frameSouth = 3; frameWest = 0; frameEast = 2; }
			case 3 -> { frameNorth = 3; frameSouth = 1; frameWest = 0; frameEast = 2; }
			default -> { }
		}
		placeBlock(world, 120, frameNorth + (random.nextFloat() > 0.9F ? 4 : 0), 4, 3, 8, clip);
		placeBlock(world, 120, frameNorth + (random.nextFloat() > 0.9F ? 4 : 0), 5, 3, 8, clip);
		placeBlock(world, 120, frameNorth + (random.nextFloat() > 0.9F ? 4 : 0), 6, 3, 8, clip);
		placeBlock(world, 120, frameSouth + (random.nextFloat() > 0.9F ? 4 : 0), 4, 3, 12, clip);
		placeBlock(world, 120, frameSouth + (random.nextFloat() > 0.9F ? 4 : 0), 5, 3, 12, clip);
		placeBlock(world, 120, frameSouth + (random.nextFloat() > 0.9F ? 4 : 0), 6, 3, 12, clip);
		placeBlock(world, 120, frameWest + (random.nextFloat() > 0.9F ? 4 : 0), 3, 3, 9, clip);
		placeBlock(world, 120, frameWest + (random.nextFloat() > 0.9F ? 4 : 0), 3, 3, 10, clip);
		placeBlock(world, 120, frameWest + (random.nextFloat() > 0.9F ? 4 : 0), 3, 3, 11, clip);
		placeBlock(world, 120, frameEast + (random.nextFloat() > 0.9F ? 4 : 0), 7, 3, 9, clip);
		placeBlock(world, 120, frameEast + (random.nextFloat() > 0.9F ? 4 : 0), 7, 3, 10, clip);
		placeBlock(world, 120, frameEast + (random.nextFloat() > 0.9F ? 4 : 0), 7, 3, 11, clip);
		if (!this.mob) {
			int wy = worldY(3), wx = worldX(5, 6), wz = worldZ(5, 6);
			if (clip.contains(wx, wy, wz)) {
				this.mob = true;
				world.set(wx, wy, wz, 52, 0, 2); // aqz.ax mob spawner
				world.silverfishSpawner(wx, wy, wz);
			}
		}
		return true;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putBoolean("Mob", this.mob);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.mob = t.requireBoolean("Mob");
	}
}
