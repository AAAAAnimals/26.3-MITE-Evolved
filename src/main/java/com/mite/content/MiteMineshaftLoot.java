package com.mite.content;

import java.util.ArrayList;
import java.util.List;

/** agh.a的原顺序/权重/数量；yc声明确定身份，mk的ya/yn/ItemIngot门限附于条目。 */
public final class MiteMineshaftLoot {
	private MiteMineshaftLoot() { }
	private static MiteStructureChestLoot.Entry item(String key, int metadata, int min, int max, int weight, int stack, int day) {
		// yc默认16；ItemIngot/ItemChain=8，ItemRock=32，ItemShard/ItemNugget=64。
		// 不能把现代64当原堆叠上限，即使当前表的数量通常不触发拆分。
		if (stack == 64) {
			stack = key.equals("tnt") ? 4 : key.equals("rail") ? 8
					: key.endsWith("_mushroom") ? 32
					: key.endsWith("_ingot") || key.equals("rusted_iron_chain") ? 8
					: key.endsWith("_nugget") || key.endsWith("_shard") ? 64
					: key.equals("emerald") || key.equals("diamond") ? 32 : 16;
		}
		return new MiteStructureChestLoot.Entry(key, metadata, min, max, weight, stack, false, false, day);
	}
	public static final List<MiteStructureChestLoot.Entry> CONTENTS = List.of(
		item("apple",0,1,3,3,64,0), item("bread",0,1,3,15,64,0),
		item("carrot",0,1,2,2,64,0), item("potato",0,1,2,2,64,0), item("onion",0,1,2,2,64,0),
		item("cheese",0,1,3,3,64,0), item("brown_mushroom",0,1,3,5,64,0), item("red_mushroom",0,1,3,5,64,0),
		item("bowl",0,1,1,3,64,0), item("copper_nugget",0,1,5,5,64,20), item("silver_nugget",0,1,5,5,64,20),
		item("gold_nugget",0,1,5,5,64,20), item("copper_ingot",0,1,5,5,64,20), item("silver_ingot",0,1,3,3,64,20),
		item("gold_ingot",0,1,3,2,64,20), item("iron_ingot",0,1,5,5,64,20), item("rusted_iron_chain",0,1,5,5,64,0),
		item("minecraft:lapis_lazuli",4,2,5,5,64,0), item("redstone",0,2,5,5,64,0), item("emerald_shard",0,1,6,5,64,0),
		item("diamond_shard",0,1,4,3,64,0), item("emerald",0,1,2,3,64,0), item("diamond",0,1,2,1,64,0),
		item("coal",0,2,5,10,64,0), item("leather_boots",0,1,1,1,1,0), item("saddle",0,1,1,3,1,0),
		item("torch",0,1,6,10,64,0), item("flint_and_steel",0,1,1,5,1,0), item("tnt",0,1,3,5,64,0),
		item("mite:bucket_copper",0,1,1,2,8,0), item("minecraft:bucket",0,1,1,1,8,0), item("wood_shovel",0,1,1,3,1,0),
		item("rusted_iron_shovel",0,1,1,2,1,0), item("copper_shovel",0,1,1,2,1,0), item("iron_shovel",0,1,1,1,1,0),
		item("rusted_iron_hatchet",0,1,1,2,1,10), item("copper_hatchet",0,1,1,2,1,10), item("iron_hatchet",0,1,1,1,1,10),
		item("rusted_iron_axe",0,1,1,2,1,10), item("copper_axe",0,1,1,2,1,10), item("iron_axe",0,1,1,1,1,10),
		item("rusted_iron_mattock",0,1,1,2,1,10), item("copper_mattock",0,1,1,2,1,10), item("iron_mattock",0,1,1,1,1,10),
		item("rusted_iron_pickaxe",0,1,1,2,1,20), item("copper_pickaxe",0,1,1,2,1,20), item("iron_pickaxe",0,1,1,1,1,20),
		item("rusted_iron_warhammer",0,1,1,2,1,20), item("copper_warhammer",0,1,1,2,1,20), item("iron_warhammer",0,1,1,1,1,20),
		item("rail",0,2,5,1,64,0));
	public static List<MiteStructureChestLoot.Entry> withBook() {
		var entries = new ArrayList<>(CONTENTS);
		entries.add(item("enchanted_book",0,1,1,1,1,0));
		return entries;
	}
}
