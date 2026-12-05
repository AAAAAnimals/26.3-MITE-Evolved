package com.mite.content;

import java.util.List;

/** R196 aif:5-13 stronghold chest table plus the appended random enchanted book (yc.bY.b(random)). */
public final class MiteStrongholdLoot {
	private MiteStrongholdLoot() { }

	private static MiteStructureChestLoot.Entry item(String key, int metadata, int min, int max, int weight) {
		int stack = key.endsWith("_ingot") ? 8
				: key.equals("redstone") || key.equals("coal") ? 64
				: key.equals("enchanted_book") || key.endsWith("_pickaxe") ? 1 : 16;
		// R196 mk:90-100：yb(锄)/xv(鱼竿) && y<48 → 丢弃；ya(斧)/yb(锄)/ItemMattock → 10；
		// yn(镐)/ItemIngot/ItemCoin → 20；其余 0。
		boolean below48 = key.endsWith("_hoe") || key.endsWith("_fishing_rod");
		int day = key.endsWith("_axe") || key.endsWith("_battleaxe") || key.endsWith("_hatchet") || key.endsWith("_hoe")
				|| key.endsWith("_mattock") ? 10
				: key.endsWith("_pickaxe") || key.endsWith("_warhammer") || key.endsWith("_ingot")
						|| key.endsWith("_nugget") || key.endsWith("_coin") ? 20 : 0;
		return new MiteStructureChestLoot.Entry(key, metadata, min, max, weight, stack, false, below48, day);
	}

	public static final List<MiteStructureChestLoot.Entry> CONTENTS = List.of(
			item("iron_ingot", 0, 1, 5, 10),
			item("gold_ingot", 0, 1, 3, 5),
			item("redstone", 0, 4, 9, 5),
			item("coal", 0, 3, 8, 10),
			item("bread", 0, 1, 3, 15),
			item("apple", 0, 1, 3, 15),
			item("iron_pickaxe", 0, 1, 1, 1),
			item("enchanted_book", 0, 1, 1, 1)); // yc.bY.b(random)

	/** R196 ahw:5-52 chest-corridor table plus the appended random enchanted book. */
	public static final List<MiteStructureChestLoot.Entry> CORRIDOR = List.of(
			item("bread", 0, 1, 3, 15), item("apple", 0, 1, 3, 15),
			item("carrot", 0, 1, 1, 5), item("potato", 0, 1, 1, 5), item("onion", 0, 1, 1, 5),
			item("golden_apple", 0, 1, 1, 1), item("ender_pearl", 0, 1, 1, 10),
			item("emerald", 0, 1, 3, 3), item("diamond", 0, 1, 2, 2),
			item("copper_ingot", 0, 1, 5, 5), item("silver_ingot", 0, 1, 3, 3),
			item("gold_ingot", 0, 1, 3, 2), item("iron_ingot", 0, 1, 5, 5),
			item("redstone", 0, 3, 5, 5),
			item("copper_pickaxe", 0, 1, 1, 5), item("iron_pickaxe", 0, 1, 1, 5),
			item("copper_dagger", 0, 1, 1, 3), item("silver_dagger", 0, 1, 1, 3), item("iron_dagger", 0, 1, 1, 3),
			item("copper_sword", 0, 1, 1, 5), item("silver_sword", 0, 1, 1, 5), item("iron_sword", 0, 1, 1, 5),
			item("copper_battleaxe", 0, 1, 1, 2), item("iron_battleaxe", 0, 1, 1, 1),
			item("copper_warhammer", 0, 1, 1, 2), item("iron_warhammer", 0, 1, 1, 1),
			item("copper_chestplate_chain", 0, 1, 1, 5), item("copper_helmet_chain", 0, 1, 1, 5),
			item("copper_leggings_chain", 0, 1, 1, 5), item("copper_boots_chain", 0, 1, 1, 5),
			item("chainmail_chestplate", 0, 1, 1, 3), item("chainmail_helmet", 0, 1, 1, 3),
			item("chainmail_leggings", 0, 1, 1, 3), item("chainmail_boots", 0, 1, 1, 3),
			item("copper_chestplate", 0, 1, 1, 5), item("copper_helmet", 0, 1, 1, 5),
			item("copper_leggings", 0, 1, 1, 5), item("copper_boots", 0, 1, 1, 5),
			item("iron_chestplate", 0, 1, 1, 3), item("iron_helmet", 0, 1, 1, 3),
			item("iron_leggings", 0, 1, 1, 3), item("iron_boots", 0, 1, 1, 3),
			item("saddle", 0, 1, 1, 1), item("copper_horse_armor", 0, 1, 1, 1),
			item("iron_horse_armor", 0, 1, 1, 1), item("shears", 0, 1, 1, 1),
			item("enchanted_book", 0, 1, 1, 1)); // yc.bY.b(random)

	/** R196 aia:5-7 library table plus the appended random enchanted book (yc.bY.a(random,1,5,2)). */
	public static final List<MiteStructureChestLoot.Entry> LIBRARY = List.of(
			item("book", 0, 1, 3, 20),
			item("paper", 0, 2, 7, 20),
			item("map", 0, 1, 1, 1),
			item("compass", 0, 1, 1, 1),
			// aia:142/157 `yc.bY.a(par2Random, 1, 5, 2)` = xo.a(random, min=1, max=5, weight=2)：
			// 数量 1..5、权重 2（书 maxStack=1 ⇒ generate 走 else 分支，按数量拆成多本单册投到随机槽）。
			item("enchanted_book", 0, 1, 5, 2));
}
