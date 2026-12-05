package com.mite.client;

/**
 * 缺陷 #2（2026-10-22 董事长上机）重生成：R196 12 个创造页签的**逐条成员与顺序**。
 *
 * <p>数据来源（**运行时** dump，非静态推断）：
 * <pre>
 *   reference/single-port/r196-dump/harness/CreativeTabDumpMain.java
 *     Class.forName("aqz") 初始化 Block -> 逐页签调用 ww.a(List)（== axm.java:296 的 GUI 填充）
 *     -> 输出 tab / order / item_id / subtype / ref_name
 *   reference/single-port/data/R196-creative-tabs.tsv
 *     sha256 141DEB0BF7B42ED73C70E3ACB84BF91B77CD97F1E51BC51B9E85B0D22320B41D
 *   data/mite/reference/r196-creative-tab-port-mapping.tsv
 *     sha256 F15F61D2E141B1C593CEB902CCFE96B03BC24D4B05380A31CB31C47B4A50CE69
 * </pre>
 *
 * <p>R196 id -> 端口 id 的映射见 data/mite/reference/r196-creative-tab-port-mapping.tsv；
 * 无法映射的条目（端口无对应 id）见 reviews/in-game/20261022/UNMAPPED-creative-tabs.md，**不静默丢**。
 *
 * <p><b>相邻同 id 折叠</b>：R196 用子类型表达的状态差异（工作台磨损 4 态、铁砧磨损 3 态、
 * 金矿两种子类型、符文石 16 咒文、药水 53 种、附魔书 29 种）在端口是**同一个物品 + 组件**，
 * 纯 id 列表无法区分，故折叠为 1 条（数量差见 UNMAPPED 文件的统计段）。
 *
 * <p>DO NOT hand-edit：由上述 TSV 机械生成。
 */
public final class MiteCreativeTabMembership {
	private MiteCreativeTabMembership() {
	}

	/** ww.java:5 buildingBlocks — R196 顺序（dump order） */
	public static final String[] BUILDING_BLOCKS = {
			"minecraft:stone", "minecraft:grass", "minecraft:dirt", "minecraft:cobblestone",
			"minecraft:oak_planks", "minecraft:spruce_planks", "minecraft:birch_planks", "minecraft:jungle_planks",
			"minecraft:bedrock", "minecraft:sand", "minecraft:gravel", "mite:nether_gravel",
			"minecraft:gold_ore", "minecraft:iron_ore", "minecraft:coal_ore", "minecraft:oak_log",
			"minecraft:spruce_log", "minecraft:birch_log", "minecraft:jungle_log", "minecraft:sponge",
			"minecraft:glass", "minecraft:lapis_ore", "minecraft:lapis_block", "minecraft:sandstone",
			"minecraft:chiseled_sandstone", "minecraft:cut_sandstone", "mite:sacred_sandstone", "minecraft:white_wool",
			"minecraft:orange_wool", "minecraft:magenta_wool", "minecraft:light_blue_wool", "minecraft:yellow_wool",
			"minecraft:lime_wool", "minecraft:pink_wool", "minecraft:gray_wool", "minecraft:light_gray_wool",
			"minecraft:cyan_wool", "minecraft:purple_wool", "minecraft:blue_wool", "minecraft:brown_wool",
			"minecraft:green_wool", "minecraft:red_wool", "minecraft:black_wool", "minecraft:gold_block",
			"minecraft:iron_block", "minecraft:stone_slab", "minecraft:sandstone_slab", "minecraft:cobblestone_slab",
			"minecraft:brick_slab", "minecraft:stone_brick_slab", "minecraft:nether_brick_slab", "minecraft:quartz_slab",
			"minecraft:brick", "minecraft:bookshelf", "minecraft:mossy_cobblestone", "minecraft:obsidian",
			"minecraft:oak_stairs", "minecraft:diamond_ore", "minecraft:diamond_block", "minecraft:stone_stairs",
			"minecraft:redstone_ore", "minecraft:ice", "minecraft:snow_block", "minecraft:clay",
			"mite:r196_directional_pumpkin", "minecraft:netherrack", "minecraft:soul_sand", "minecraft:glowstone",
			"minecraft:jack_o_lantern", "mite:mantle", "mite:core", "minecraft:stone_bricks",
			"minecraft:mossy_stone_bricks", "minecraft:cracked_stone_bricks", "minecraft:chiseled_stone_bricks", "minecraft:melon",
			"minecraft:brick_stairs", "minecraft:stairs_stone_brick_smooth", "minecraft:mycelium", "minecraft:nether_brick",
			"minecraft:nether_brick_stairs", "minecraft:end_stone", "minecraft:oak_slab", "minecraft:spruce_slab",
			"minecraft:birch_slab", "minecraft:jungle_slab", "minecraft:sandstone_stairs", "minecraft:emerald_ore",
			"minecraft:emerald_block", "minecraft:spruce_stairs", "minecraft:birch_stairs", "minecraft:jungle_stairs",
			"minecraft:cobblestone_wall", "minecraft:mossy_cobblestone_wall", "minecraft:quartz", "minecraft:quartz_block",
			"minecraft:chiseled_quartz_block", "minecraft:quartz_pillar", "minecraft:quartz_stairs", "minecraft:white_terracotta",
			"minecraft:orange_terracotta", "minecraft:magenta_terracotta", "minecraft:light_blue_terracotta", "minecraft:yellow_terracotta",
			"minecraft:lime_terracotta", "minecraft:pink_terracotta", "minecraft:gray_terracotta", "minecraft:light_gray_terracotta",
			"minecraft:cyan_terracotta", "minecraft:purple_terracotta", "minecraft:blue_terracotta", "minecraft:brown_terracotta",
			"minecraft:green_terracotta", "minecraft:red_terracotta", "minecraft:black_terracotta", "minecraft:hay_block",
			"minecraft:terracotta", "minecraft:coal_block", "mite:runestone_adamantium", "minecraft:copper_ore",
			"mite:silver_ore", "mite:mithril_ore", "mite:adamantium_ore", "mite:copper_block",
			"mite:silver_block", "mite:mithril_block", "mite:adamantium_block", "mite:obsidian_stairs",
			"mite:runestone_mithril", "mite:ancient_metal_block"
	
	};

	/** ww.java:6 decorations — R196 顺序（dump order） */
	public static final String[] DECORATIONS = {
			"minecraft:oak_sapling", "minecraft:spruce_sapling", "minecraft:birch_sapling", "minecraft:jungle_sapling",
			"minecraft:oak_leaves", "minecraft:spruce_leaves", "minecraft:birch_leaves", "minecraft:jungle_leaves",
			"mite:thrown_web", "minecraft:short_grass", "minecraft:fern", "minecraft:dead_bush",
			"mite:witherwood", "minecraft:dandelion", "mite:flower_rose", "mite:flower_orchid",
			"mite:flower_allium", "mite:flower_tulip", "mite:flower_dahlia", "mite:flower_daisy",
			"minecraft:brown_mushroom", "minecraft:red_mushroom", "minecraft:torch", "minecraft:chest",
			"mite:tool_table_flint",
			"mite:tool_table_copper", "mite:tool_table_silver", "mite:tool_table_gold",
			"mite:tool_table_iron", "mite:tool_table_ancient_metal", "mite:tool_table_mithril", "mite:tool_table_adamantium",
			"mite:tool_table_obsidian", "mite:tool_table_obsidian_spruce", "mite:tool_table_obsidian_birch", "mite:tool_table_obsidian_jungle",
			"minecraft:furnace", "minecraft:ladder", "minecraft:snow_block",
			"minecraft:cactus", "minecraft:jukebox", "minecraft:oak_fence", "minecraft:infested_stone",
			"minecraft:infested_cobblestone", "minecraft:infested_stone_bricks", "minecraft:iron_bars", "minecraft:glass_pane",
			"minecraft:vine", "minecraft:lily_pad", "minecraft:nether_brick_fence", "minecraft:enchanting_table",
			"minecraft:end_portal_frame", "minecraft:ender_chest", "mite:iron_anvil", "minecraft:trapped_chest",
			"minecraft:white_carpet", "minecraft:orange_carpet", "minecraft:magenta_carpet", "minecraft:light_blue_carpet",
			"minecraft:yellow_carpet", "minecraft:lime_carpet", "minecraft:pink_carpet", "minecraft:gray_carpet",
			"minecraft:light_gray_carpet", "minecraft:cyan_carpet", "minecraft:purple_carpet", "minecraft:blue_carpet",
			"minecraft:brown_carpet", "minecraft:green_carpet", "minecraft:red_carpet", "minecraft:black_carpet",
			"mite:ancient_metal_fence", "mite:copper_fence", "mite:silver_fence", "mite:gold_fence",
			"mite:mithril_fence", "mite:adamantium_fence", "mite:furnace_clay", "mite:furnace_sandstone",
			"mite:furnace_obsidian", "mite:furnace_netherrack", "mite:copper_anvil", "mite:silver_anvil",
			"mite:gold_anvil", "mite:mithril_anvil", "mite:adamantium_anvil", "mite:copper_chest",
			"mite:silver_chest", "mite:gold_chest", "mite:iron_chest", "mite:mithril_chest",
			"mite:adamantium_chest", "mite:emerald_enchanting_table", "minecraft:bush", "mite:furnace_hardened_clay",
			"mite:ancient_metal_anvil", "mite:ancient_metal_chest", "minecraft:painting", "minecraft:sign",
			"minecraft:red_bed", "minecraft:item_frame", "minecraft:flower_pot", "minecraft:skeleton_skull",
			"minecraft:wither_skeleton_skull", "minecraft:zombie_head", "minecraft:player_head", "minecraft:creeper_head"
	
	};

	/** ww.java:7 redstone — R196 顺序（dump order） */
	public static final String[] REDSTONE_BLOCKS = {
			"minecraft:dispenser", "minecraft:note_block", "minecraft:sticky_piston", "minecraft:piston",
			"minecraft:tnt", "minecraft:lever", "minecraft:stone_pressure_plate", "minecraft:redstone_torch",
			"minecraft:oak_button", "minecraft:oak_trapdoor", "minecraft:oak_fence_gate", "minecraft:redstone_lamp",
			"minecraft:tripwire", "minecraft:light_weighted_pressure_plate", "minecraft:heavy_weighted_pressure_plate", "minecraft:daylight_detector",
			"minecraft:redstone_block", "minecraft:hopper", "minecraft:dropper", "minecraft:oak_door",
			"minecraft:iron_door", "minecraft:redstone", "minecraft:repeater", "minecraft:comparator",
			"mite:copper_door", "mite:silver_door", "mite:gold_door", "mite:mithril_door",
			"mite:adamantium_door", "mite:ancient_metal_door"
	
	};

	/** ww.java:8 transportation — R196 顺序（dump order） */
	public static final String[] TRANSPORTATION = {
			"minecraft:powered_rail", "minecraft:detector_rail", "minecraft:rail", "minecraft:activator_rail",
			"minecraft:minecart", "minecraft:saddle", "minecraft:oak_boat", "minecraft:chest_minecart",
			"minecraft:furnace_minecart", "mite:iron_carrot_on_a_stick", "minecraft:tnt_minecart", "minecraft:hopper_minecart",
			"mite:copper_carrot_on_a_stick", "mite:silver_carrot_on_a_stick", "mite:gold_carrot_on_a_stick", "mite:mithril_carrot_on_a_stick",
			"mite:adamantium_carrot_on_a_stick", "mite:flint_carrot_on_a_stick", "mite:obsidian_carrot_on_a_stick", "mite:ancient_metal_carrot_on_a_stick"
	
	};

	/** ww.java:9 misc — R196 顺序（dump order） */
	public static final String[] MISC = {
			"minecraft:spawner", "minecraft:dragon_egg", "minecraft:beacon", "mite:bowl",
			"minecraft:bucket", "minecraft:water_bucket", "minecraft:lava_bucket", "minecraft:snowball",
			"minecraft:paper", "minecraft:book", "mite:gelatinous_sphere_green", "mite:gelatinous_sphere_ochre",
			"mite:gelatinous_sphere_crimson", "mite:gelatinous_sphere_gray", "mite:gelatinous_sphere_black", "minecraft:bone",
			"minecraft:ender_pearl", "minecraft:ender_eye", "minecraft:experience_bottle", "mite:fireball",
			"minecraft:writable_book", "minecraft:map", "minecraft:firework_star", "minecraft:iron_horse_armor",
			"minecraft:golden_horse_armor", "mite:copper_horse_armor", "mite:silver_horse_armor", "mite:mithril_horse_armor",
			"mite:adamantium_horse_armor", "mite:ancient_metal_horse_armor", "mite:bucket_copper", "mite:bucket_silver",
			"mite:bucket_gold", "mite:bucket_mithril", "mite:bucket_adamantium", "mite:bucket_ancient_metal",
			"mite:bucket_copper_water", "mite:bucket_silver_water", "mite:bucket_gold_water", "mite:bucket_mithril_water",
			"mite:bucket_adamantium_water", "mite:bucket_ancient_metal_water", "mite:bucket_copper_lava", "mite:bucket_silver_lava",
			"mite:bucket_gold_lava", "mite:bucket_mithril_lava", "mite:bucket_adamantium_lava", "mite:bucket_ancient_metal_lava",
			"mite:bowl_water", "mite:bottle_of_disenchanting", "mite:copper_coin", "mite:silver_coin",
			"mite:gold_coin", "mite:bucket_copper_stone", "mite:bucket_silver_stone", "mite:bucket_gold_stone",
			"mite:bucket_iron_stone", "mite:bucket_mithril_stone", "mite:bucket_adamantium_stone", "mite:bucket_ancient_metal_stone",
			"mite:ancient_metal_coin", "mite:mithril_coin", "mite:adamantium_coin", "minecraft:record",
			"mite:record_underworld", "mite:record_descent", "mite:record_wanderer", "mite:record_legends"
	
	};

	/** ww.java:11 food — R196 顺序（dump order） */
	public static final String[] FOOD_AND_DRINKS = {
			"minecraft:apple", "mite:bowl_mushroom_stew", "minecraft:bread", "minecraft:porkchop",
			"minecraft:cooked_porkchop", "minecraft:golden_apple", "minecraft:enchanted_golden_apple", "minecraft:milk_bucket",
			"mite:fish_large_raw", "minecraft:cooked_cod", "minecraft:sugar", "minecraft:cake",
			"minecraft:cookie", "minecraft:melon", "minecraft:beef", "minecraft:cooked_beef",
			"minecraft:chicken", "minecraft:cooked_chicken", "minecraft:rotten_flesh", "minecraft:spider_eye",
			"minecraft:carrot", "minecraft:potato", "minecraft:baked_potato", "minecraft:poisonous_potato",
			"minecraft:pumpkin_pie", "mite:bucket_copper_milk", "mite:bucket_silver_milk", "mite:bucket_gold_milk",
			"mite:bucket_mithril_milk", "mite:bucket_adamantium_milk", "mite:bucket_ancient_metal_milk", "mite:bowl_milk",
			"minecraft:mutton", "minecraft:cooked_mutton", "mite:cheese", "mite:flour",
			"mite:dough", "mite:chocolate", "mite:onion", "mite:bowl_beef_stew",
			"mite:bowl_chicken_soup", "mite:bowl_vegetable_soup", "mite:bowl_ice_cream", "mite:bowl_salad",
			"mite:bowl_cream_of_mushroom_soup", "mite:bowl_cream_of_vegetable_soup", "mite:bowl_pumpkin_soup", "mite:orange",
			"mite:banana", "mite:bowl_mashed_potato", "mite:bowl_sorbet", "mite:blueberries",
			"mite:bowl_porridge", "mite:bowl_cereal", "mite:fish_large_cooked", "mite:worm_raw",
			"mite:worm_cooked"
	
	};

	/** ww.java:12 tools — R196 顺序（dump order） */
	public static final String[] TOOLS_AND_UTILITIES = {
			"minecraft:iron_shovel", "minecraft:iron_pickaxe", "minecraft:iron_axe", "minecraft:flint_and_steel",
			"mite:wood_shovel", "minecraft:golden_shovel", "minecraft:golden_pickaxe", "minecraft:golden_axe",
			"minecraft:iron_hoe", "minecraft:golden_hoe", "minecraft:compass", "mite:iron_fishing_rod",
			"minecraft:clock", "minecraft:shears", "minecraft:lead", "minecraft:name_tag",
			"mite:copper_pickaxe", "mite:silver_pickaxe", "mite:mithril_pickaxe", "mite:adamantium_pickaxe",
			"mite:rusted_iron_pickaxe", "mite:flint_shovel", "mite:copper_shovel", "mite:silver_shovel",
			"mite:mithril_shovel", "mite:adamantium_shovel", "mite:rusted_iron_shovel", "mite:flint_hatchet",
			"mite:flint_axe", "mite:copper_axe", "mite:silver_axe", "mite:mithril_axe",
			"mite:adamantium_axe", "mite:rusted_iron_axe", "mite:copper_hoe", "mite:silver_hoe",
			"mite:mithril_hoe", "mite:adamantium_hoe", "mite:rusted_iron_hoe", "mite:copper_mattock",
			"mite:silver_mattock", "mite:gold_mattock", "mite:iron_mattock", "mite:mithril_mattock",
			"mite:adamantium_mattock", "mite:rusted_iron_mattock", "mite:copper_scythe", "mite:silver_scythe",
			"mite:gold_scythe", "mite:iron_scythe", "mite:mithril_scythe", "mite:adamantium_scythe",
			"mite:rusted_iron_scythe", "mite:copper_shears", "mite:silver_shears", "mite:gold_shears",
			"mite:mithril_shears", "mite:adamantium_shears", "mite:flint_knife", "mite:copper_knife",
			"mite:silver_knife", "mite:gold_knife", "mite:iron_knife", "mite:mithril_knife",
			"mite:adamantium_knife", "mite:rusted_iron_knife", "mite:ancient_metal_knife", "mite:copper_hatchet",
			"mite:silver_hatchet", "mite:gold_hatchet", "mite:iron_hatchet", "mite:mithril_hatchet",
			"mite:adamantium_hatchet", "mite:rusted_iron_hatchet", "mite:rusted_iron_shears", "mite:copper_fishing_rod",
			"mite:silver_fishing_rod", "mite:gold_fishing_rod", "mite:mithril_fishing_rod", "mite:adamantium_fishing_rod",
			"mite:obsidian_shovel", "mite:obsidian_knife", "mite:obsidian_hatchet", "mite:obsidian_axe",
			"mite:flint_fishing_rod", "mite:obsidian_fishing_rod", "mite:ancient_metal_pickaxe", "mite:ancient_metal_shovel",
			"mite:ancient_metal_axe", "mite:ancient_metal_hoe", "mite:ancient_metal_mattock", "mite:ancient_metal_scythe",
			"mite:ancient_metal_shears", "mite:ancient_metal_hatchet", "mite:ancient_metal_fishing_rod", "minecraft:enchanted_book"
	
	};

	/** ww.java:13 combat — R196 顺序（dump order） */
	public static final String[] COMBAT = {
			"minecraft:bow", "minecraft:iron_sword", "minecraft:golden_sword", "minecraft:leather_helmet",
			"minecraft:leather_chestplate", "minecraft:leather_leggings", "minecraft:leather_boots", "minecraft:chainmail_helmet",
			"minecraft:chainmail_chestplate", "minecraft:chainmail_leggings", "minecraft:chainmail_boots", "minecraft:iron_helmet",
			"minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots", "minecraft:golden_helmet",
			"minecraft:golden_chestplate", "minecraft:golden_leggings", "minecraft:golden_boots", "mite:copper_warhammer",
			"mite:silver_warhammer", "mite:gold_warhammer", "mite:iron_warhammer", "mite:mithril_warhammer",
			"mite:adamantium_warhammer", "mite:rusted_iron_warhammer", "mite:copper_battleaxe", "mite:silver_battleaxe",
			"mite:gold_battleaxe", "mite:iron_battleaxe", "mite:mithril_battleaxe", "mite:adamantium_battleaxe",
			"mite:rusted_iron_battleaxe", "mite:wood_cudgel", "mite:wood_club", "mite:copper_sword",
			"mite:silver_sword", "mite:mithril_sword", "mite:adamantium_sword", "mite:rusted_iron_sword",
			"mite:copper_dagger", "mite:silver_dagger", "mite:gold_dagger", "mite:iron_dagger",
			"mite:mithril_dagger", "mite:adamantium_dagger", "mite:rusted_iron_dagger", "mite:flint_arrow",
			"mite:copper_arrow", "mite:silver_arrow", "mite:gold_arrow", "mite:iron_arrow",
			"mite:mithril_arrow", "mite:adamantium_arrow", "mite:rusted_iron_arrow", "mite:mithril_bow",
			"mite:obsidian_arrow", "mite:copper_helmet", "mite:silver_helmet", "mite:mithril_helmet",
			"mite:adamantium_helmet", "mite:copper_helmet_chain", "mite:silver_helmet_chain", "mite:gold_helmet_chain",
			"mite:mithril_helmet_chain", "mite:adamantium_helmet_chain", "mite:rusted_iron_helmet", "mite:rusted_iron_helmet_chain",
			"mite:copper_chestplate", "mite:silver_chestplate", "mite:mithril_chestplate", "mite:adamantium_chestplate",
			"mite:copper_chestplate_chain", "mite:silver_chestplate_chain", "mite:gold_chestplate_chain", "mite:mithril_chestplate_chain",
			"mite:adamantium_chestplate_chain", "mite:rusted_iron_chestplate", "mite:rusted_iron_chestplate_chain", "mite:copper_leggings",
			"mite:silver_leggings", "mite:mithril_leggings", "mite:adamantium_leggings", "mite:copper_leggings_chain",
			"mite:silver_leggings_chain", "mite:gold_leggings_chain", "mite:mithril_leggings_chain", "mite:adamantium_leggings_chain",
			"mite:rusted_iron_leggings", "mite:rusted_iron_leggings_chain", "mite:copper_boots", "mite:silver_boots",
			"mite:mithril_boots", "mite:adamantium_boots", "mite:copper_boots_chain", "mite:silver_boots_chain",
			"mite:gold_boots_chain", "mite:mithril_boots_chain", "mite:adamantium_boots_chain", "mite:rusted_iron_boots",
			"mite:rusted_iron_boots_chain", "mite:ancient_metal_warhammer", "mite:ancient_metal_battleaxe", "mite:ancient_metal_sword",
			"mite:ancient_metal_dagger", "mite:ancient_metal_arrow", "mite:ancient_metal_bow", "mite:ancient_metal_helmet",
			"mite:ancient_metal_helmet_chain", "mite:ancient_metal_chestplate", "mite:ancient_metal_chestplate_chain", "mite:ancient_metal_leggings",
			"mite:ancient_metal_leggings_chain", "mite:ancient_metal_boots", "mite:ancient_metal_boots_chain", "minecraft:enchanted_book"
	
	};

	/** ww.java:14 brewing — R196 顺序（dump order） */
	public static final String[] BREWING = {
			"minecraft:ghast_tear", "minecraft:potion", "minecraft:splash_potion", "minecraft:glass_bottle",
			"minecraft:fermented_spider_eye", "minecraft:blaze_powder", "minecraft:magma_cream", "minecraft:brewing_stand",
			"minecraft:cauldron", "minecraft:glistering_melon_slice"
	
	};

	/** ww.java:15 materials — R196 顺序（dump order） */
	public static final String[] MATERIALS = {
			"minecraft:coal", "minecraft:charcoal", "minecraft:diamond", "minecraft:iron_ingot",
			"minecraft:gold_ingot", "minecraft:stick", "minecraft:string", "minecraft:feather",
			"minecraft:gunpowder", "minecraft:wheat_seeds", "minecraft:wheat", "minecraft:flint",
			"minecraft:leather", "minecraft:brick", "minecraft:clay", "minecraft:sugar_cane",
			"minecraft:egg", "minecraft:glowstone_dust", "minecraft:ink_sac", "minecraft:red_dye",
			"minecraft:green_dye", "minecraft:cocoa_beans", "minecraft:lapis_lazuli", "minecraft:purple_dye",
			"minecraft:cyan_dye", "minecraft:light_gray_dye", "minecraft:gray_dye", "minecraft:pink_dye",
			"minecraft:lime_dye", "minecraft:yellow_dye", "minecraft:light_blue_dye", "minecraft:magenta_dye",
			"minecraft:orange_dye", "minecraft:bone_meal", "minecraft:pumpkin_seeds", "minecraft:melon_seeds",
			"minecraft:blaze_rod", "minecraft:gold_nugget", "minecraft:nether_wart", "minecraft:emerald",
			"minecraft:nether_star", "minecraft:nether_brick", "minecraft:quartz", "mite:copper_nugget",
			"mite:silver_nugget", "minecraft:iron_nugget", "mite:mithril_nugget", "mite:adamantium_nugget",
			"mite:ancient_metal_nugget", "mite:copper_ingot", "mite:silver_ingot", "mite:mithril_ingot",
			"mite:adamantium_ingot", "mite:ancient_metal_ingot", "mite:emerald_shard", "mite:diamond_shard",
			"mite:quartz_shard", "mite:glass_shard", "mite:obsidian_shard", "mite:copper_chain",
			"mite:silver_chain", "mite:gold_chain", "mite:iron_chain", "mite:mithril_chain",
			"mite:adamantium_chain", "mite:rusted_iron_chain", "mite:sinew", "mite:manure",
			"mite:ancient_metal_chain"
	
	};

	/** ww.java:10 search — GUI 动态生成（axm 里按名字搜索全部物品） */
	public static final String[] SEARCH = {
	};

	/** ww.java:16 inventory — GUI 动态生成（玩家背包） */
	public static final String[] INVENTORY = {
	};

	/** 每页签条目数（index = R196 页序号 0..11；search / inventory 恒 0）。 */
	public static final int[] COUNTS = { 130, 107, 30, 20, 68, 57, 96, 116, 10, 69, 0, 0 };

	public static final int TOTAL = 703;
}
