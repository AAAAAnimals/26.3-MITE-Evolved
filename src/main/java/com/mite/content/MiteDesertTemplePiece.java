package com.mite.content;

import java.util.Random;

/** S1-066 结构准备：沙漠/丛林金字塔组件（canonical {@code ahl}，21×15×21；4 个宝箱状态）。 */
public final class MiteDesertTemplePiece extends MiteTemplePiece {
	private final boolean[] hasPlacedChest = new boolean[4];

	public MiteDesertTemplePiece() {
	}

	public MiteDesertTemplePiece(Random rand, int x, int z) {
		super(rand, x, 64, z, 21, 15, 21);
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putBoolean("hasPlacedChest0", this.hasPlacedChest[0]);
		t.putBoolean("hasPlacedChest1", this.hasPlacedChest[1]);
		t.putBoolean("hasPlacedChest2", this.hasPlacedChest[2]);
		t.putBoolean("hasPlacedChest3", this.hasPlacedChest[3]);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.hasPlacedChest[0] = t.requireBoolean("hasPlacedChest0");
		this.hasPlacedChest[1] = t.requireBoolean("hasPlacedChest1");
		this.hasPlacedChest[2] = t.requireBoolean("hasPlacedChest2");
		this.hasPlacedChest[3] = t.requireBoolean("hasPlacedChest3");
	}

	/** canonical {@code ahl.a(abw,Random,agf):46-256}. */
	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		fill(world, clip, 0, -4, 0, this.width - 1, 0, this.depth - 1, SANDSTONE, SANDSTONE, false);
		for (int i = 1; i <= 9; i++) {
			fill(world, clip, i, i, i, this.width - 1 - i, i, this.depth - 1 - i, SANDSTONE, SANDSTONE, false);
			fill(world, clip, i + 1, i, i + 1, this.width - 2 - i, i, this.depth - 2 - i, 0, 0, false);
		}
		for (int x = 0; x < this.width; x++) {
			for (int z = 0; z < this.depth; z++) {
				fillDown(world, SANDSTONE, 0, x, -5, z, clip);
			}
		}
		int stair3 = adjustedMetadata(SANDSTONE_STAIRS, 3);
		int stair2 = adjustedMetadata(SANDSTONE_STAIRS, 2);
		int stair0 = adjustedMetadata(SANDSTONE_STAIRS, 0);
		int stair1 = adjustedMetadata(SANDSTONE_STAIRS, 1);
		int orange = 1;
		int blue = 11;
		fill(world, clip, 0, 0, 0, 4, 9, 4, SANDSTONE, 0, false);
		fill(world, clip, 1, 10, 1, 3, 10, 3, SANDSTONE, SANDSTONE, false);
		placeBlock(world, SANDSTONE_STAIRS, stair3, 2, 10, 0, clip);
		placeBlock(world, SANDSTONE_STAIRS, stair2, 2, 10, 4, clip);
		placeBlock(world, SANDSTONE_STAIRS, stair0, 0, 10, 2, clip);
		placeBlock(world, SANDSTONE_STAIRS, stair1, 4, 10, 2, clip);
		fill(world, clip, this.width - 5, 0, 0, this.width - 1, 9, 4, SANDSTONE, 0, false);
		fill(world, clip, this.width - 4, 10, 1, this.width - 2, 10, 3, SANDSTONE, SANDSTONE, false);
		placeBlock(world, SANDSTONE_STAIRS, stair3, this.width - 3, 10, 0, clip);
		placeBlock(world, SANDSTONE_STAIRS, stair2, this.width - 3, 10, 4, clip);
		placeBlock(world, SANDSTONE_STAIRS, stair0, this.width - 5, 10, 2, clip);
		placeBlock(world, SANDSTONE_STAIRS, stair1, this.width - 1, 10, 2, clip);
		fill(world, clip, 8, 0, 0, 12, 4, 4, SANDSTONE, 0, false);
		fill(world, clip, 9, 1, 0, 11, 3, 4, 0, 0, false);
		placeBlock(world, SANDSTONE, 2, 9, 1, 1, clip);
		placeBlock(world, SANDSTONE, 2, 9, 2, 1, clip);
		placeBlock(world, SANDSTONE, 2, 9, 3, 1, clip);
		placeBlock(world, SANDSTONE, 2, 10, 3, 1, clip);
		placeBlock(world, SANDSTONE, 2, 11, 3, 1, clip);
		placeBlock(world, SANDSTONE, 2, 11, 2, 1, clip);
		placeBlock(world, SANDSTONE, 2, 11, 1, 1, clip);
		fill(world, clip, 4, 1, 1, 8, 3, 3, SANDSTONE, 0, false);
		fill(world, clip, 4, 1, 2, 8, 2, 2, 0, 0, false);
		fill(world, clip, 12, 1, 1, 16, 3, 3, SANDSTONE, 0, false);
		fill(world, clip, 12, 1, 2, 16, 2, 2, 0, 0, false);
		fill(world, clip, 5, 4, 5, this.width - 6, 4, this.depth - 6, SANDSTONE, SANDSTONE, false);
		fill(world, clip, 9, 4, 9, 11, 4, 11, 0, 0, false);
		fillMetadata(world, clip, 8, 1, 8, 8, 3, 8, SANDSTONE, 2, SANDSTONE, 2, false);
		fillMetadata(world, clip, 12, 1, 8, 12, 3, 8, SANDSTONE, 2, SANDSTONE, 2, false);
		fillMetadata(world, clip, 8, 1, 12, 8, 3, 12, SANDSTONE, 2, SANDSTONE, 2, false);
		fillMetadata(world, clip, 12, 1, 12, 12, 3, 12, SANDSTONE, 2, SANDSTONE, 2, false);
		fill(world, clip, 1, 1, 5, 4, 4, 11, SANDSTONE, SANDSTONE, false);
		fill(world, clip, this.width - 5, 1, 5, this.width - 2, 4, 11, SANDSTONE, SANDSTONE, false);
		fill(world, clip, 6, 7, 9, 6, 7, 11, SANDSTONE, SANDSTONE, false);
		fill(world, clip, this.width - 7, 7, 9, this.width - 7, 7, 11, SANDSTONE, SANDSTONE, false);
		fillMetadata(world, clip, 5, 5, 9, 5, 7, 11, SANDSTONE, 2, SANDSTONE, 2, false);
		fillMetadata(world, clip, this.width - 6, 5, 9, this.width - 6, 7, 11, SANDSTONE, 2, SANDSTONE, 2, false);
		placeBlock(world, 0, 0, 5, 5, 10, clip);
		placeBlock(world, 0, 0, 5, 6, 10, clip);
		placeBlock(world, 0, 0, 6, 6, 10, clip);
		placeBlock(world, 0, 0, this.width - 6, 5, 10, clip);
		placeBlock(world, 0, 0, this.width - 6, 6, 10, clip);
		placeBlock(world, 0, 0, this.width - 7, 6, 10, clip);
		fill(world, clip, 2, 4, 4, 2, 6, 4, 0, 0, false);
		fill(world, clip, this.width - 3, 4, 4, this.width - 3, 6, 4, 0, 0, false);
		placeBlock(world, SANDSTONE_STAIRS, stair3, 2, 4, 5, clip);
		placeBlock(world, SANDSTONE_STAIRS, stair3, 2, 3, 4, clip);
		placeBlock(world, SANDSTONE_STAIRS, stair3, this.width - 3, 4, 5, clip);
		placeBlock(world, SANDSTONE_STAIRS, stair3, this.width - 3, 3, 4, clip);
		fill(world, clip, 1, 1, 3, 2, 2, 3, SANDSTONE, SANDSTONE, false);
		fill(world, clip, this.width - 3, 1, 3, this.width - 2, 2, 3, SANDSTONE, SANDSTONE, false);
		placeBlock(world, SANDSTONE_STAIRS, 0, 1, 1, 2, clip);
		placeBlock(world, SANDSTONE_STAIRS, 0, this.width - 2, 1, 2, clip);
		// A01-008: ahl.java:119 keeps this slab above the entrance stair, at local y=2.
		placeBlock(world, STONE_SLAB, 1, 1, 2, 2, clip);
		placeBlock(world, STONE_SLAB, 1, this.width - 2, 2, 2, clip);
		placeBlock(world, SANDSTONE_STAIRS, stair1, 2, 1, 2, clip);
		placeBlock(world, SANDSTONE_STAIRS, stair0, this.width - 3, 1, 2, clip);
		fill(world, clip, 4, 3, 5, 4, 3, 18, SANDSTONE, SANDSTONE, false);
		fill(world, clip, this.width - 5, 3, 5, this.width - 5, 3, 17, SANDSTONE, SANDSTONE, false);
		fill(world, clip, 3, 1, 5, 4, 2, 16, 0, 0, false);
		fill(world, clip, this.width - 6, 1, 5, this.width - 5, 2, 16, 0, 0, false);
		// A01-008: ahl.java:128-132 writes full sandstone (24), not sandstone stairs (128).
		for (int z = 5; z <= 17; z += 2) {
			placeBlock(world, SANDSTONE, 2, 4, 1, z, clip);
			placeBlock(world, SANDSTONE, 1, 4, 2, z, clip);
			placeBlock(world, SANDSTONE, 2, this.width - 5, 1, z, clip);
			placeBlock(world, SANDSTONE, 1, this.width - 5, 2, z, clip);
		}
		placeBlock(world, WOOL, orange, 10, 0, 7, clip);
		placeBlock(world, WOOL, orange, 10, 0, 8, clip);
		placeBlock(world, WOOL, orange, 9, 0, 9, clip);
		placeBlock(world, WOOL, orange, 11, 0, 9, clip);
		placeBlock(world, WOOL, orange, 8, 0, 10, clip);
		placeBlock(world, WOOL, orange, 12, 0, 10, clip);
		placeBlock(world, WOOL, orange, 7, 0, 10, clip);
		placeBlock(world, WOOL, orange, 13, 0, 10, clip);
		placeBlock(world, WOOL, orange, 9, 0, 11, clip);
		placeBlock(world, WOOL, orange, 11, 0, 11, clip);
		placeBlock(world, WOOL, orange, 10, 0, 12, clip);
		placeBlock(world, WOOL, orange, 10, 0, 13, clip);
		placeBlock(world, WOOL, blue, 10, 0, 10, clip);
		for (int x = 0; x <= this.width - 1; x += this.width - 1) {
			placeBlock(world, SANDSTONE, 2, x, 2, 1, clip);
			placeBlock(world, WOOL, orange, x, 2, 2, clip);
			placeBlock(world, SANDSTONE, 2, x, 2, 3, clip);
			placeBlock(world, SANDSTONE, 2, x, 3, 1, clip);
			placeBlock(world, WOOL, orange, x, 3, 2, clip);
			placeBlock(world, SANDSTONE, 2, x, 3, 3, clip);
			placeBlock(world, WOOL, orange, x, 4, 1, clip);
			placeBlock(world, SANDSTONE, 1, x, 4, 2, clip);
			placeBlock(world, WOOL, orange, x, 4, 3, clip);
			placeBlock(world, SANDSTONE, 2, x, 5, 1, clip);
			placeBlock(world, WOOL, orange, x, 5, 2, clip);
			placeBlock(world, SANDSTONE, 2, x, 5, 3, clip);
			placeBlock(world, WOOL, orange, x, 6, 1, clip);
			placeBlock(world, SANDSTONE, 1, x, 6, 2, clip);
			placeBlock(world, WOOL, orange, x, 6, 3, clip);
			placeBlock(world, WOOL, orange, x, 7, 1, clip);
			placeBlock(world, WOOL, orange, x, 7, 2, clip);
			placeBlock(world, WOOL, orange, x, 7, 3, clip);
			placeBlock(world, SANDSTONE, 2, x, 8, 1, clip);
			placeBlock(world, SANDSTONE, 2, x, 8, 2, clip);
			placeBlock(world, SANDSTONE, 2, x, 8, 3, clip);
		}
		for (int x = 2; x <= this.width - 3; x += this.width - 3 - 2) {
			placeBlock(world, SANDSTONE, 2, x - 1, 2, 0, clip);
			placeBlock(world, WOOL, orange, x, 2, 0, clip);
			placeBlock(world, SANDSTONE, 2, x + 1, 2, 0, clip);
			placeBlock(world, SANDSTONE, 2, x - 1, 3, 0, clip);
			placeBlock(world, WOOL, orange, x, 3, 0, clip);
			placeBlock(world, SANDSTONE, 2, x + 1, 3, 0, clip);
			placeBlock(world, WOOL, orange, x - 1, 4, 0, clip);
			placeBlock(world, SANDSTONE, 1, x, 4, 0, clip);
			placeBlock(world, WOOL, orange, x + 1, 4, 0, clip);
			placeBlock(world, SANDSTONE, 2, x - 1, 5, 0, clip);
			placeBlock(world, WOOL, orange, x, 5, 0, clip);
			placeBlock(world, SANDSTONE, 2, x + 1, 5, 0, clip);
			placeBlock(world, WOOL, orange, x - 1, 6, 0, clip);
			placeBlock(world, SANDSTONE, 1, x, 6, 0, clip);
			placeBlock(world, WOOL, orange, x + 1, 6, 0, clip);
			placeBlock(world, WOOL, orange, x - 1, 7, 0, clip);
			placeBlock(world, WOOL, orange, x, 7, 0, clip);
			placeBlock(world, WOOL, orange, x + 1, 7, 0, clip);
			placeBlock(world, SANDSTONE, 2, x - 1, 8, 0, clip);
			placeBlock(world, SANDSTONE, 2, x, 8, 0, clip);
			placeBlock(world, SANDSTONE, 2, x + 1, 8, 0, clip);
		}
		fillMetadata(world, clip, 8, 4, 0, 12, 6, 0, SANDSTONE, 2, SANDSTONE, 2, false);
		placeBlock(world, 0, 0, 8, 6, 0, clip);
		placeBlock(world, 0, 0, 12, 6, 0, clip);
		placeBlock(world, WOOL, orange, 9, 5, 0, clip);
		placeBlock(world, SANDSTONE, 1, 10, 5, 0, clip);
		placeBlock(world, WOOL, orange, 11, 5, 0, clip);
		fillMetadata(world, clip, 8, -14, 8, 12, -11, 12, SANDSTONE, 2, SANDSTONE, 2, false);
		fillMetadata(world, clip, 8, -10, 8, 12, -10, 12, SANDSTONE, 1, SANDSTONE, 1, false);
		fillMetadata(world, clip, 8, -9, 8, 12, -9, 12, SANDSTONE, 2, SANDSTONE, 2, false);
		fill(world, clip, 8, -8, 8, 12, -1, 12, SANDSTONE, SANDSTONE, false);
		fill(world, clip, 9, -11, 9, 11, -1, 11, 0, 0, false);
		placeBlock(world, STONE_PRESSURE_PLATE, 0, 10, -11, 10, clip);
		fill(world, clip, 9, -13, 9, 11, -13, 11, TNT, 0, false);
		placeBlock(world, 0, 0, 8, -11, 10, clip);
		placeBlock(world, 0, 0, 8, -10, 10, clip);
		placeBlock(world, SANDSTONE, 1, 7, -10, 10, clip);
		placeBlock(world, SANDSTONE, 2, 7, -11, 10, clip);
		placeBlock(world, 0, 0, 12, -11, 10, clip);
		placeBlock(world, 0, 0, 12, -10, 10, clip);
		placeBlock(world, SANDSTONE, 1, 13, -10, 10, clip);
		placeBlock(world, SANDSTONE, 2, 13, -11, 10, clip);
		placeBlock(world, 0, 0, 10, -11, 8, clip);
		placeBlock(world, 0, 0, 10, -10, 8, clip);
		placeBlock(world, SANDSTONE, 1, 10, -10, 7, clip);
		placeBlock(world, SANDSTONE, 2, 10, -11, 7, clip);
		placeBlock(world, 0, 0, 10, -11, 12, clip);
		placeBlock(world, 0, 0, 10, -10, 12, clip);
		placeBlock(world, SANDSTONE, 1, 10, -10, 13, clip);
		placeBlock(world, SANDSTONE, 2, 10, -11, 13, clip);
		placeRelativeAdjusted(world, TORCH, 8, -10, 10, 1, clip);
		placeRelativeAdjusted(world, TORCH, 12, -10, 10, 2, clip);
		placeRelativeAdjusted(world, TORCH, 10, -10, 8, 4, clip);
		placeRelativeAdjusted(world, TORCH, 10, -10, 12, 3, clip);
		float[] chances = {0.1F};
		for (int i = 0; i < 4; i++) {
			if (!this.hasPlacedChest[i]) {
				int dx = CHEST_OFFSET_X[i] * 2;
				int dz = CHEST_OFFSET_Z[i] * 2;
				String direction = i == 0 ? "SOUTH" : i == 1 ? "EAST" : i == 2 ? "NORTH" : "WEST";
				this.hasPlacedChest[i] = placeTempleChest(world, random, clip, 10 + dx, -11, 10 + dz, direction,
						MiteTempleLoot.DESERT, chances);
			}
		}
		return true;
	}

	public static final int SANDSTONE = 24, SANDSTONE_STAIRS = 128, WOOL = 35, STONE_SLAB = 44,
			TORCH = 50, TNT = 46, STONE_PRESSURE_PLATE = 70;
	/** canonical {@code r.a} / {@code r.b}: chest offsets ordered SOUTH/EAST/NORTH/WEST. */
	private static final int[] CHEST_OFFSET_X = {0, -1, 0, 1};
	private static final int[] CHEST_OFFSET_Z = {1, 0, -1, 0};
}
