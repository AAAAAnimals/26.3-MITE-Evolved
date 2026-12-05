package com.mite.content;

import java.util.List;

/** R196 ahc.a:5-16, in original order. yc declarations establish each item identity. */
public final class MiteNetherFortressLoot {
	private MiteNetherFortressLoot() { }
	private static MiteStructureChestLoot.Entry entry(String key, int min, int max, int weight, int stack) {
		return new MiteStructureChestLoot.Entry(key, 0, min, max, weight, stack, false, false,
				key.equals("gold_ingot") ? 20 : 0);
	}
	public static final List<MiteStructureChestLoot.Entry> CONTENTS = List.of(
			entry("diamond_shard",1,3,5,64), entry("gold_ingot",1,3,15,8),
			entry("golden_sword",1,1,5,1), entry("golden_chestplate",1,1,5,1),
			entry("flint_and_steel",1,1,5,1), entry("nether_wart",3,7,5,64),
			entry("saddle",1,1,10,1), entry("golden_horse_armor",1,1,8,1),
			entry("copper_horse_armor",1,1,5,1), entry("iron_horse_armor",1,1,3,1));
}
