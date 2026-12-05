package com.mite.content;

import java.util.List;

/**
 * R196 主世界怪物房地牢宝箱表（canonical {@code afp.a:4-46}，41 项）+ 表尾随机附魔书（{@code yc.bY.b(rand)}，权重1）。
 *
 * <p>R196 {@code mk.generateChestContents:88-104} 的性质量：
 * {@code (yb=hoe || xv=fishing_rod) && y<48 → 丢弃}（{@code disallowedBelow48}）；
 * {@code min_day_of_world}：{@code ya=axe / yb=hoe / ItemMattock → 10}、{@code yn=pickaxe / ItemIngot / ItemCoin → 20}、其余 {@code 0}。
 *
 * <p>物品名按端口注册表约定（{@code minecraft:} 优先、缺省回退 {@code mite:}）；未注册者在运行时**跳过并记录**（
 * 见适配器 {@code fillChest}），不回退默认物品。**待核**：{@code *_fishing_rod}（flint/copper/iron）与
 * {@code rusted_iron_shears} 端口注册名。
 */
public final class MiteDungeonLoot {
	private MiteDungeonLoot() { }

	private static MiteStructureChestLoot.Entry item(String key, int min, int max, int weight, int day, boolean below48) {
		return new MiteStructureChestLoot.Entry(key, 0, min, max, weight, 64, false, below48, day);
	}

	/** canonical {@code afp.a:4-46} `chest_contents`（overworld）+ 表尾随机附魔书。 */
	public static final List<MiteStructureChestLoot.Entry> CONTENTS = List.of(
			item("bread", 1, 1, 10, 0, false),
			item("carrot", 1, 1, 5, 0, false),
			item("potato", 1, 1, 5, 0, false),
			item("onion", 1, 1, 5, 0, false),
			item("wheat", 1, 4, 10, 0, false),
			item("golden_apple", 1, 1, 1, 0, false),
			item("copper_coin", 1, 4, 10, 20, false),
			item("silver_coin", 1, 2, 2, 20, false),
			item("gold_coin", 1, 1, 1, 20, false),
			item("saddle", 1, 1, 10, 0, false),
			item("gunpowder", 1, 4, 10, 0, false),
			item("string", 1, 4, 10, 0, false),
			item("bowl", 1, 1, 3, 0, false),
			item("bucket_copper", 1, 1, 5, 0, false),
			item("bucket", 1, 1, 3, 0, false),
			item("music_disc_13", 1, 1, 5, 0, false),
			item("music_disc_cat", 1, 1, 5, 0, false),
			item("name_tag", 1, 1, 10, 0, false),
			item("golden_horse_armor", 1, 1, 2, 0, false),
			item("copper_horse_armor", 1, 1, 5, 0, false),
			item("iron_horse_armor", 1, 1, 1, 0, false),
			item("rusted_iron_shears", 1, 1, 3, 0, false),
			item("flint_fishing_rod", 1, 1, 5, 0, true),
			item("copper_fishing_rod", 1, 1, 3, 0, true),
			item("iron_fishing_rod", 1, 1, 2, 0, true),
			item("wood_shovel", 1, 1, 2, 0, false),
			item("rusted_iron_shovel", 1, 1, 2, 0, false),
			item("copper_shovel", 1, 1, 1, 0, false),
			item("rusted_iron_hoe", 1, 1, 2, 10, true),
			item("copper_hoe", 1, 1, 1, 10, true),
			item("rusted_iron_mattock", 1, 1, 2, 10, false),
			item("copper_mattock", 1, 1, 1, 10, false),
			item("rusted_iron_dagger", 1, 1, 2, 0, false),
			item("copper_dagger", 1, 1, 1, 0, false),
			item("silver_dagger", 1, 1, 1, 0, false),
			item("rusted_iron_sword", 1, 1, 2, 0, false),
			item("copper_sword", 1, 1, 1, 0, false),
			item("rusted_iron_battleaxe", 1, 1, 2, 10, false),
			item("copper_battleaxe", 1, 1, 1, 10, false),
			item("rusted_iron_warhammer", 1, 1, 2, 20, false),
			item("copper_warhammer", 1, 1, 1, 20, false),
			item("enchanted_book", 1, 1, 1, 0, false)); // yc.bY.b(random)
}
