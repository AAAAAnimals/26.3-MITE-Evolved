package com.mite.content;

import java.util.List;

/**
 * R196 神庙宝箱/发射器表：
 * <ul>
 *   <li>{@code ahl.i}（沙漠神庙 12 项）与 {@code ahm.l}（丛林神庙 9 项）；</li>
 *   <li>{@code ahm.m}（丛林陷阱发射器：燧石箭）。</li>
 * </ul>
 * 物品名按端口注册表约定（{@code minecraft:} 优先、缺省回退 {@code mite:}）；stack 用于决定 mk 的单堆/多堆分支
 * （多数量条目 stack≥count 时为单堆，与 R196 一致）。
 */
public final class MiteTempleLoot {
	private MiteTempleLoot() { }

	private static MiteStructureChestLoot.Entry item(String key, int metadata, int min, int max, int weight, int stack) {
		// R196 mk:90-100：yb(锄)/xv(鱼竿) && y<48 → 丢弃；ya(斧)/yb(锄)/ItemMattock → 10；
		// yn(镐)/ItemIngot(含 Nugget)/ItemCoin → 20；其余 0。
		boolean below48 = key.endsWith("_hoe") || key.endsWith("_fishing_rod");
		int day = key.endsWith("_axe") || key.endsWith("_battleaxe") || key.endsWith("_hatchet") || key.endsWith("_hoe")
				|| key.endsWith("_mattock") ? 10
				: key.endsWith("_pickaxe") || key.endsWith("_warhammer") || key.endsWith("_ingot")
						|| key.endsWith("_nugget") || key.endsWith("_coin") ? 20 : 0;
		return new MiteStructureChestLoot.Entry(key, metadata, min, max, weight, stack, false, below48, day);
	}

	/** R196 ahl:5-18 desert-temple chest table + appended random enchanted book (yc.bY.b(random)). */
	public static final List<MiteStructureChestLoot.Entry> DESERT = List.of(
			item("diamond_shard", 0, 1, 3, 3, 64),
			item("gold_nugget", 0, 2, 7, 15, 64),
			item("emerald_shard", 0, 1, 3, 2, 64),
			item("bone", 0, 4, 6, 20, 64),
			item("rotten_flesh", 0, 3, 7, 16, 64),
			item("saddle", 0, 1, 1, 3, 1),
			item("bowl", 0, 1, 1, 3, 1),
			item("paper", 0, 1, 1, 1, 1),
			item("flower_pot", 0, 1, 1, 1, 1),
			item("iron_horse_armor", 0, 1, 1, 1, 1),
			item("silver_horse_armor", 0, 1, 1, 1, 1),
			item("golden_horse_armor", 0, 1, 1, 1, 1),
			item("enchanted_book", 0, 1, 1, 1, 1)); // yc.bY.b(random)

	/** R196 ahm:8-18 jungle-temple chest table + appended random enchanted book (yc.bY.b(random)). */
	public static final List<MiteStructureChestLoot.Entry> JUNGLE = List.of(
			item("diamond_shard", 0, 1, 3, 3, 64),
			item("gold_nugget", 0, 2, 7, 15, 64),
			item("emerald_shard", 0, 1, 3, 2, 64),
			item("bone", 0, 4, 6, 20, 64),
			item("rotten_flesh", 0, 3, 7, 16, 64),
			item("saddle", 0, 1, 1, 3, 1),
			item("iron_horse_armor", 0, 1, 1, 1, 1),
			item("silver_horse_armor", 0, 1, 1, 1, 1),
			item("golden_horse_armor", 0, 1, 1, 1, 1),
			item("enchanted_book", 0, 1, 1, 1, 1)); // yc.bY.b(random)

	/** R196 ahm:19 dispenser table m: flint arrow. */
	public static final List<MiteStructureChestLoot.Entry> JUNGLE_TRAP = List.of(
			item("mite:flint_arrow", 0, 2, 7, 30, 64));
}
