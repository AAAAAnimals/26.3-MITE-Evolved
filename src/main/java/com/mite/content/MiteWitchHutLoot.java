package com.mite.content;

import java.util.List;

/** ahp.chest_contents:6-36，药水保留R196 damage值，现代药水映射未齐不得替换。 */
public final class MiteWitchHutLoot {
	private MiteWitchHutLoot() { }
	private static MiteStructureChestLoot.Entry entry(String key,int meta,int min,int max,int weight,int stack,int day) {
		return new MiteStructureChestLoot.Entry(key,meta,min,max,weight,stack,false,false,day);
	}
	public static final List<MiteStructureChestLoot.Entry> CONTENTS=List.of(
		entry("glass_bottle",0,1,2,3,8,0),
		entry("red_mushroom",0,1,4,8,32,0), entry("brown_mushroom",0,1,3,5,32,0),
		entry("bowl",0,1,1,3,16,0), entry("sugar_cane",0,1,5,8,16,0),
		entry("flint_shard",0,1,3,5,64,0), entry("flint_knife",0,1,1,3,1,0), entry("flint_hatchet",0,1,1,3,1,10),
		entry("stick",0,1,3,5,32,0), entry("rotten_flesh",0,1,3,5,16,0), entry("string",0,1,2,3,16,0),
		entry("chicken",0,1,2,3,16,0), entry("feather",0,1,2,3,16,0), entry("leather",0,1,2,3,16,0),
		entry("white_wool",0,1,2,3,8,0), entry("bone",0,1,2,3,16,0), entry("sugar",0,1,3,5,16,0),
		entry("pumpkin_seeds",0,1,2,3,16,0), entry("apple",0,1,2,3,16,0), entry("carrot",0,1,2,3,16,0),
		entry("potato",0,1,2,3,16,0), entry("onion",0,1,2,3,16,0),
		// 2026-10-15（GM §3「一律移除」）：R196 ahp:29-30 = aqz.ai（蒲公英）+ aqz.aj damage 2（绒球葱/allium）
		// ⇒ 改指端口忠实载体 mite:flower_dandelion / mite:flower_allium（vanilla 花已移除）。
		entry("flower_dandelion",0,1,2,3,32,0), entry("flower_allium",2,1,2,3,32,0),
		entry("potion",8227,1,1,1,1,0), entry("potion",8261,1,1,1,1,0),
		entry("potion",16388,1,1,1,1,0), entry("potion",16424,1,1,1,1,0),
		entry("potion",16426,1,1,1,1,0), entry("potion",16460,1,1,1,1,0));
}
