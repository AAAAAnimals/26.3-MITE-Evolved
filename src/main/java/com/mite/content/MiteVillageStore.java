package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：村庄商店（canonical {@code aji}，10×6×7；Chest 字段）。 */
public final class MiteVillageStore extends MiteVillagePiece {
	private boolean chest;

	/** R196 aji:5-61 mk table (item, metadata, min, max, weight); stack limit per yc item class. */
	public static final List<MiteStructureChestLoot.Entry> CONTENTS = List.of(
			item("emerald_shard", 0, 1, 3, 2), item("diamond_shard", 0, 1, 3, 1),
			item("copper_nugget", 0, 1, 5, 5), item("silver_nugget", 0, 1, 5, 5),
			item("gold_nugget", 0, 1, 8, 5), item("iron_nugget", 0, 1, 5, 5),
			item("copper_ingot", 0, 1, 3, 3), item("iron_ingot", 0, 1, 3, 3),
			item("copper_coin", 0, 1, 20, 15), item("silver_coin", 0, 1, 10, 10), item("gold_coin", 0, 1, 3, 5),
			item("bread", 0, 1, 3, 15), item("apple", 0, 1, 3, 15),
			item("leather_chestplate", 0, 1, 1, 5), item("leather_helmet", 0, 1, 1, 5),
			item("leather_leggings", 0, 1, 1, 5), item("leather_boots", 0, 1, 1, 5),
			item("saddle", 0, 1, 1, 3),
			item("copper_helmet", 0, 1, 1, 5), item("copper_chestplate", 0, 1, 1, 5),
			item("copper_leggings", 0, 1, 1, 5), item("copper_boots", 0, 1, 1, 5),
			item("copper_helmet_chain", 0, 1, 1, 5), item("copper_chestplate_chain", 0, 1, 1, 5),
			item("copper_leggings_chain", 0, 1, 1, 5), item("copper_boots_chain", 0, 1, 1, 5),
			item("iron_helmet", 0, 1, 1, 5), item("iron_chestplate", 0, 1, 1, 5),
			item("iron_leggings", 0, 1, 1, 5), item("iron_boots", 0, 1, 1, 5),
			item("chainmail_helmet", 0, 1, 1, 5), item("chainmail_chestplate", 0, 1, 1, 5),
			item("chainmail_leggings", 0, 1, 1, 5), item("chainmail_boots", 0, 1, 1, 5),
			item("copper_shovel", 0, 1, 1, 5), item("iron_shovel", 0, 1, 1, 5),
			item("copper_hoe", 0, 1, 1, 5), item("iron_hoe", 0, 1, 1, 5),
			item("copper_mattock", 0, 1, 1, 5), item("iron_mattock", 0, 1, 1, 5),
			item("copper_hatchet", 0, 1, 1, 5), item("iron_hatchet", 0, 1, 1, 5),
			item("copper_axe", 0, 1, 1, 5), item("iron_axe", 0, 1, 1, 5),
			item("copper_shears", 0, 1, 1, 5), item("shears", 0, 1, 1, 5),
			item("copper_scythe", 0, 1, 1, 5), item("copper_pickaxe", 0, 1, 1, 5),
			item("copper_dagger", 0, 1, 1, 5), item("iron_dagger", 0, 1, 1, 5),
			item("copper_sword", 0, 1, 1, 5), item("iron_sword", 0, 1, 1, 5),
			item("copper_warhammer", 0, 1, 1, 5), item("iron_warhammer", 0, 1, 1, 5),
			item("copper_battleaxe", 0, 1, 1, 5), item("iron_battleaxe", 0, 1, 1, 5));

	private static MiteStructureChestLoot.Entry item(String key, int metadata, int min, int max, int weight) {
		int stack = key.endsWith("_ingot") || key.endsWith("_coin") || key.contains("_chain") || key.equals("saddle")
				|| key.equals("chainmail_helmet") || key.equals("chainmail_chestplate")
				|| key.equals("chainmail_leggings") || key.equals("chainmail_boots") ? 8
				: key.endsWith("_shard") || key.endsWith("_nugget") ? 64 : 16;
		// R196 mk:90-100：yb(锄)/xv(鱼竿) && y<48 → 丢弃；ya(斧)/yb(锄)/ItemMattock → 10；
		// yn(镐)/ItemIngot(含 Nugget)/ItemCoin → 20；其余 0。
		boolean below48 = key.endsWith("_hoe") || key.endsWith("_fishing_rod");
		int day = key.endsWith("_axe") || key.endsWith("_battleaxe") || key.endsWith("_hatchet") || key.endsWith("_hoe")
				|| key.endsWith("_mattock") ? 10
				: key.endsWith("_pickaxe") || key.endsWith("_warhammer") || key.endsWith("_ingot")
						|| key.endsWith("_nugget") || key.endsWith("_coin") ? 20 : 0;
		return new MiteStructureChestLoot.Entry(key, metadata, min, max, weight, stack, false, below48, day);
	}

	public MiteVillageStore() {
	}

	public MiteVillageStore(MiteVillageStartPiece s, int depth, Random rand, MiteStructureBoundingBox bb, int dir) {
		super(s, depth);
		this.coordBaseMode = dir;
		this.boundingBox = bb;
	}

	public static MiteVillageStore create(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		MiteStructureBoundingBox bb = MiteStructureBoundingBox.oriented(x, y, z, 0, 0, 0, 10, 6, 7, dir);
		return sizeOk(bb) && MiteStructurePiece.findIntersecting(list, bb) == null ? new MiteVillageStore(s, depth, rand, bb, dir) : null;
	}

	@Override
	protected void writeFields(MiteStructureTag t) {
		super.writeFields(t);
		t.putBoolean("Chest", this.chest);
	}

	@Override
	protected void readFields(MiteStructureTag t) {
		super.readFields(t);
		this.chest = t.requireBoolean("Chest");
	}

	@Override
	public boolean place(MiteStructurePlacementWorld world, Random random, MiteStructureBoundingBox clip) {
		if (!prepareGround(world, clip, 6)) return true;
		fill(world, clip, 0, 1, 0, 9, 4, 6, 0, 0, false);
		fill(world, clip, 0, 0, 0, 9, 0, 6, 4, 4, false);
		fill(world, clip, 0, 4, 0, 9, 4, 6, 4, 4, false);
		// R196 aji:105 uses aqz.ap (ID 44, single stone slab), not the
		// double-slab ID 43.
		fill(world, clip, 0, 5, 0, 9, 5, 6, 44, 44, false);
		fill(world, clip, 1, 5, 1, 8, 5, 5, 0, 0, false);
		fill(world, clip, 1, 1, 0, 2, 3, 0, 5, 5, false);
		fill(world, clip, 0, 1, 0, 0, 4, 0, 17, 17, false);
		fill(world, clip, 3, 1, 0, 3, 4, 0, 17, 17, false);
		fill(world, clip, 0, 1, 6, 0, 4, 6, 17, 17, false);
		placeBlock(world, 5, 0, 3, 3, 1, clip);
		fill(world, clip, 3, 1, 2, 3, 3, 2, 5, 5, false);
		fill(world, clip, 4, 1, 3, 5, 3, 3, 5, 5, false);
		fill(world, clip, 0, 1, 1, 0, 3, 5, 5, 5, false);
		fill(world, clip, 1, 1, 6, 5, 3, 6, 5, 5, false);
		fill(world, clip, 5, 1, 0, 5, 3, 0, 85, 85, false);
		fill(world, clip, 9, 1, 0, 9, 3, 0, 85, 85, false);
		fill(world, clip, 6, 1, 4, 9, 4, 6, 4, 4, false);
		placeBlock(world, 10, 0, 7, 1, 5, clip);
		placeBlock(world, 10, 0, 8, 1, 5, clip);
		// aji:121-122：商店通风口是铁栅栏（aqz.bu = 101），不是木栅栏。
		placeBlock(world, 101, 0, 9, 2, 5, clip);
		placeBlock(world, 101, 0, 9, 2, 4, clip);
		fill(world, clip, 7, 2, 4, 8, 2, 5, 0, 0, false);
		fill(world, clip, 6, 1, 3, 6, 1, 3, 4, 4, false);
		// aji:125-126：两台熔炉用坐标基变换后的元数据放 (6,2,3) 与 (6,3,3)。
		placeRelativeAdjusted(world, 61, 6, 2, 3, 5, clip);
		placeRelativeAdjusted(world, 61, 6, 3, 3, 5, clip);
		placeBlock(world, 43, 0, 8, 1, 1, clip);
		for (int[] p : new int[][] {{0,2,2},{0,2,4},{2,2,6},{4,2,6}}) placeBlock(world, 102, 0, p[0], p[1], p[2], clip);
		placeBlock(world, 85, 0, 2, 1, 4, clip);
		placeBlock(world, 72, 0, 2, 2, 4, clip);
		placeBlock(world, 5, 0, 1, 1, 5, clip);
		placeBlock(world, 53, stairMetadata(3), 2, 1, 5, clip);
		placeBlock(world, 53, stairMetadata(1), 1, 1, 4, clip);
		for (int x = 6; x <= 8; x++) if (blockAt(world, x, 0, -1, clip) == 0 && blockAt(world, x, -1, -1, clip) != 0) placeBlock(world, 67, stairMetadata(3), x, 0, -1, clip);
		// R196 clearUpward 在后、fillDown 在前（canonical ait.b:602-612 先清列）：本件 clearY=6。
		{
			for (int z = 0; z < 7; z++) {
				for (int x = 0; x < 10; x++) {
					clearUpward(world, x, 6, z, clip);
					fillDown(world, 4, 0, x, -1, z, clip);
				}
			}
		}
		// R196 aji:137-146 iron chest at relative (5,1,5), SOUTH facing, store loot table.
		if (!this.chest) {
			int wx = worldX(5, 5), wy = worldY(1), wz = worldZ(5, 5);
			if (clip.contains(wx, wy, wz)) {
				this.chest = true;
				world.villageStoreChest(random, wx, wy, wz, clip);
			}
		}
		return true;
	}
}
