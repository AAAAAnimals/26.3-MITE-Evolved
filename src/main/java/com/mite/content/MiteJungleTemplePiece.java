package com.mite.content;

import java.util.Random;

/** S1-066 结构准备：丛林神庙组件（canonical {@code ahm}，12×10×15；主宝箱/隐藏宝箱/两陷阱状态）。 */
public final class MiteJungleTemplePiece extends MiteTemplePiece {
	private boolean placedMainChest;
	private boolean placedHiddenChest;
	private boolean placedTrap1;
	private boolean placedTrap2;

	public MiteJungleTemplePiece() {
	}

	public MiteJungleTemplePiece(Random rand, int x, int z) {
		super(rand, x, 64, z, 12, 10, 15);
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putBoolean("placedMainChest", this.placedMainChest);
		t.putBoolean("placedHiddenChest", this.placedHiddenChest);
		t.putBoolean("placedTrap1", this.placedTrap1);
		t.putBoolean("placedTrap2", this.placedTrap2);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.placedMainChest = t.requireBoolean("placedMainChest");
		this.placedHiddenChest = t.requireBoolean("placedHiddenChest");
		this.placedTrap1 = t.requireBoolean("placedTrap1");
		this.placedTrap2 = t.requireBoolean("placedTrap2");
	}

	public static final int STONE_STAIRS = 67, CHEST = 54, STONE_BRICKS = 98, LEVER = 69,
			REDSTONE_WIRE = 55, MOSSY_COBBLESTONE = 48, TRIPWIRE_HOOK = 131, TRIPWIRE = 132,
			VINE = 106, REPEATER = 93, STICKY_PISTON = 29, DISPENSER = 23;

	/** canonical {@code ahm.a(abw,Random,agf):48-249}. */
	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		if (!alignToGround(world, clip, 0)) {
			return false;
		}
		MiteJungleMaterial material = new MiteJungleMaterial();
		int stair3 = adjustedMetadata(STONE_STAIRS, 3);
		int stair2 = adjustedMetadata(STONE_STAIRS, 2);
		int stair0 = adjustedMetadata(STONE_STAIRS, 0);
		int stair1 = adjustedMetadata(STONE_STAIRS, 1);
		fillMaterial(world, clip, 0, -4, 0, this.width - 1, 0, this.depth - 1, false, random, material);
		fillMaterial(world, clip, 2, 1, 2, 9, 2, 2, false, random, material);
		fillMaterial(world, clip, 2, 1, 12, 9, 2, 12, false, random, material);
		fillMaterial(world, clip, 2, 1, 3, 2, 2, 11, false, random, material);
		fillMaterial(world, clip, 9, 1, 3, 9, 2, 11, false, random, material);
		fillMaterial(world, clip, 1, 3, 1, 10, 6, 1, false, random, material);
		fillMaterial(world, clip, 1, 3, 13, 10, 6, 13, false, random, material);
		fillMaterial(world, clip, 1, 3, 2, 1, 6, 12, false, random, material);
		fillMaterial(world, clip, 10, 3, 2, 10, 6, 12, false, random, material);
		fillMaterial(world, clip, 2, 3, 2, 9, 3, 12, false, random, material);
		fillMaterial(world, clip, 2, 6, 2, 9, 6, 12, false, random, material);
		fillMaterial(world, clip, 3, 7, 3, 8, 7, 11, false, random, material);
		fillMaterial(world, clip, 4, 8, 4, 7, 8, 10, false, random, material);
		fill(world, clip, 3, 1, 3, 8, 2, 11, 0, 0, false);
		fill(world, clip, 4, 3, 6, 7, 3, 9, 0, 0, false);
		fill(world, clip, 2, 4, 2, 9, 5, 12, 0, 0, false);
		fill(world, clip, 4, 6, 5, 7, 6, 9, 0, 0, false);
		fill(world, clip, 5, 7, 6, 6, 7, 8, 0, 0, false);
		fill(world, clip, 5, 1, 2, 6, 2, 2, 0, 0, false);
		fill(world, clip, 5, 2, 12, 6, 2, 12, 0, 0, false);
		fill(world, clip, 5, 5, 1, 6, 5, 1, 0, 0, false);
		fill(world, clip, 5, 5, 13, 6, 5, 13, 0, 0, false);
		placeBlock(world, 0, 0, 1, 5, 5, clip);
		placeBlock(world, 0, 0, 10, 5, 5, clip);
		placeBlock(world, 0, 0, 1, 5, 9, clip);
		placeBlock(world, 0, 0, 10, 5, 9, clip);
		for (int z = 0; z <= 14; z += 14) {
			fillMaterial(world, clip, 2, 4, z, 2, 5, z, false, random, material);
			fillMaterial(world, clip, 4, 4, z, 4, 5, z, false, random, material);
			fillMaterial(world, clip, 7, 4, z, 7, 5, z, false, random, material);
			fillMaterial(world, clip, 9, 4, z, 9, 5, z, false, random, material);
		}
		fillMaterial(world, clip, 5, 6, 0, 6, 6, 0, false, random, material);
		for (int x = 0; x <= 11; x += 11) {
			for (int z = 2; z <= 12; z += 2) {
				fillMaterial(world, clip, x, 4, z, x, 5, z, false, random, material);
			}
			fillMaterial(world, clip, x, 6, 5, x, 6, 5, false, random, material);
			fillMaterial(world, clip, x, 6, 9, x, 6, 9, false, random, material);
		}
		fillMaterial(world, clip, 2, 7, 2, 2, 9, 2, false, random, material);
		fillMaterial(world, clip, 9, 7, 2, 9, 9, 2, false, random, material);
		fillMaterial(world, clip, 2, 7, 12, 2, 9, 12, false, random, material);
		fillMaterial(world, clip, 9, 7, 12, 9, 9, 12, false, random, material);
		fillMaterial(world, clip, 4, 9, 4, 4, 9, 4, false, random, material);
		fillMaterial(world, clip, 7, 9, 4, 7, 9, 4, false, random, material);
		fillMaterial(world, clip, 4, 9, 10, 4, 9, 10, false, random, material);
		fillMaterial(world, clip, 7, 9, 10, 7, 9, 10, false, random, material);
		fillMaterial(world, clip, 5, 9, 7, 6, 9, 7, false, random, material);
		placeBlock(world, STONE_STAIRS, stair3, 5, 9, 6, clip);
		placeBlock(world, STONE_STAIRS, stair3, 6, 9, 6, clip);
		placeBlock(world, STONE_STAIRS, stair2, 5, 9, 8, clip);
		placeBlock(world, STONE_STAIRS, stair2, 6, 9, 8, clip);
		placeBlock(world, STONE_STAIRS, stair3, 4, 0, 0, clip);
		placeBlock(world, STONE_STAIRS, stair3, 5, 0, 0, clip);
		placeBlock(world, STONE_STAIRS, stair3, 6, 0, 0, clip);
		placeBlock(world, STONE_STAIRS, stair3, 7, 0, 0, clip);
		placeBlock(world, STONE_STAIRS, stair3, 4, 1, 8, clip);
		placeBlock(world, STONE_STAIRS, stair3, 4, 2, 9, clip);
		placeBlock(world, STONE_STAIRS, stair3, 4, 3, 10, clip);
		placeBlock(world, STONE_STAIRS, stair3, 7, 1, 8, clip);
		placeBlock(world, STONE_STAIRS, stair3, 7, 2, 9, clip);
		placeBlock(world, STONE_STAIRS, stair3, 7, 3, 10, clip);
		fillMaterial(world, clip, 4, 1, 9, 4, 1, 9, false, random, material);
		fillMaterial(world, clip, 7, 1, 9, 7, 1, 9, false, random, material);
		fillMaterial(world, clip, 4, 1, 10, 7, 2, 10, false, random, material);
		fillMaterial(world, clip, 5, 4, 5, 6, 4, 5, false, random, material);
		placeBlock(world, STONE_STAIRS, stair0, 4, 4, 5, clip);
		placeBlock(world, STONE_STAIRS, stair1, 7, 4, 5, clip);
		for (int i = 0; i < 4; i++) {
			placeBlock(world, STONE_STAIRS, stair2, 5, -i, 6 + i, clip);
			placeBlock(world, STONE_STAIRS, stair2, 6, -i, 6 + i, clip);
			fill(world, clip, 5, -i, 7 + i, 6, -i, 9 + i, 0, 0, false);
		}
		fill(world, clip, 1, -3, 12, 10, -1, 13, 0, 0, false);
		fill(world, clip, 1, -3, 1, 3, -1, 13, 0, 0, false);
		fill(world, clip, 1, -3, 1, 9, -1, 5, 0, 0, false);
		for (int z = 1; z <= 13; z += 2) {
			fillMaterial(world, clip, 1, -3, z, 1, -2, z, false, random, material);
		}
		for (int z = 2; z <= 12; z += 2) {
			fillMaterial(world, clip, 1, -1, z, 3, -1, z, false, random, material);
		}
		fillMaterial(world, clip, 2, -2, 1, 5, -2, 1, false, random, material);
		fillMaterial(world, clip, 7, -2, 1, 9, -2, 1, false, random, material);
		fillMaterial(world, clip, 6, -3, 1, 6, -3, 1, false, random, material);
		fillMaterial(world, clip, 6, -1, 1, 6, -1, 1, false, random, material);
		placeBlock(world, TRIPWIRE_HOOK, adjustedMetadata(TRIPWIRE_HOOK, 3) | 4, 1, -3, 8, clip);
		placeBlock(world, TRIPWIRE_HOOK, adjustedMetadata(TRIPWIRE_HOOK, 1) | 4, 4, -3, 8, clip);
		placeBlock(world, TRIPWIRE, 4, 2, -3, 8, clip);
		placeBlock(world, TRIPWIRE, 4, 3, -3, 8, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 5, -3, 7, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 5, -3, 6, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 5, -3, 5, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 5, -3, 4, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 5, -3, 3, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 5, -3, 2, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 5, -3, 1, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 4, -3, 1, clip);
		placeBlock(world, MOSSY_COBBLESTONE, 0, 3, -3, 1, clip);
		if (!this.placedTrap1) {
			this.placedTrap1 = placeTempleDispenser(world, random, clip, 3, -2, 1, 2, MiteTempleLoot.JUNGLE_TRAP, 2);
		}
		placeBlock(world, VINE, 15, 3, -2, 2, clip);
		placeBlock(world, TRIPWIRE_HOOK, adjustedMetadata(TRIPWIRE_HOOK, 2) | 4, 7, -3, 1, clip);
		placeBlock(world, TRIPWIRE_HOOK, adjustedMetadata(TRIPWIRE_HOOK, 0) | 4, 7, -3, 5, clip);
		placeBlock(world, TRIPWIRE, 4, 7, -3, 2, clip);
		placeBlock(world, TRIPWIRE, 4, 7, -3, 3, clip);
		placeBlock(world, TRIPWIRE, 4, 7, -3, 4, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 8, -3, 6, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 9, -3, 6, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 9, -3, 5, clip);
		placeBlock(world, MOSSY_COBBLESTONE, 0, 9, -3, 4, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 9, -2, 4, clip);
		if (!this.placedTrap2) {
			this.placedTrap2 = placeTempleDispenser(world, random, clip, 9, -2, 3, 4, MiteTempleLoot.JUNGLE_TRAP, 2);
		}
		placeBlock(world, VINE, 15, 8, -1, 3, clip);
		placeBlock(world, VINE, 15, 8, -2, 3, clip);
		if (!this.placedMainChest) {
			this.placedMainChest = placeTempleChest(world, random, clip, 8, -3, 3, "WEST", MiteTempleLoot.JUNGLE, null);
		}
		placeBlock(world, MOSSY_COBBLESTONE, 0, 9, -3, 2, clip);
		placeBlock(world, MOSSY_COBBLESTONE, 0, 8, -3, 1, clip);
		placeBlock(world, MOSSY_COBBLESTONE, 0, 4, -3, 5, clip);
		placeBlock(world, MOSSY_COBBLESTONE, 0, 5, -2, 5, clip);
		placeBlock(world, MOSSY_COBBLESTONE, 0, 5, -1, 5, clip);
		placeBlock(world, MOSSY_COBBLESTONE, 0, 6, -3, 5, clip);
		placeBlock(world, MOSSY_COBBLESTONE, 0, 7, -2, 5, clip);
		placeBlock(world, MOSSY_COBBLESTONE, 0, 7, -1, 5, clip);
		placeBlock(world, MOSSY_COBBLESTONE, 0, 8, -3, 5, clip);
		fillMaterial(world, clip, 9, -1, 1, 9, -1, 5, false, random, material);
		fill(world, clip, 8, -3, 8, 10, -1, 10, 0, 0, false);
		placeBlock(world, STONE_BRICKS, 3, 8, -2, 11, clip);
		placeBlock(world, STONE_BRICKS, 3, 9, -2, 11, clip);
		placeBlock(world, STONE_BRICKS, 3, 10, -2, 11, clip);
		int lever = leverMetadata(2);
		placeBlock(world, LEVER, lever, 8, -2, 12, clip);
		placeBlock(world, LEVER, lever, 9, -2, 12, clip);
		placeBlock(world, LEVER, lever, 10, -2, 12, clip);
		fillMaterial(world, clip, 8, -3, 8, 8, -3, 10, false, random, material);
		fillMaterial(world, clip, 10, -3, 8, 10, -3, 10, false, random, material);
		placeBlock(world, MOSSY_COBBLESTONE, 0, 10, -2, 9, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 8, -2, 9, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 8, -2, 10, clip);
		placeBlock(world, REDSTONE_WIRE, 0, 10, -1, 9, clip);
		placeRelativeAdjusted(world, STICKY_PISTON, 9, -2, 8, 1, clip);
		placeRelativeAdjusted(world, STICKY_PISTON, 10, -2, 8, 4, clip);
		placeRelativeAdjusted(world, STICKY_PISTON, 10, -1, 8, 4, clip);
		placeBlock(world, REPEATER, adjustedMetadata(REPEATER, 2), 10, -2, 10, clip);
		if (!this.placedHiddenChest) {
			float[] chances = {0.25F};
			this.placedHiddenChest = placeTempleChest(world, random, clip, 9, -3, 10, "SOUTH", MiteTempleLoot.JUNGLE, chances);
		}
		return true;
	}

	/** canonical {@code apb.d(this.c(aqz.aO.cF, meta))}: lever metadata = apbD(ait.c(69, meta)). */
	private int leverMetadata(int baseModeMetadata) {
		int oriented = adjustedMetadata(LEVER, baseModeMetadata);
		return switch (oriented) {
			case 1 -> 5;
			case 2 -> 4;
			case 3 -> 3;
			case 4 -> 2;
			case 5 -> 1;
			default -> 0;
		};
	}
}
