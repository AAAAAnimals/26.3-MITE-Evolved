package com.mite.content;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * 从配方层剔除「已移除物品」的配方。
 *
 * <p>vanilla 配方多以产物命名（{@code minecraft:iron_pickaxe} 等），故按配方 id 路径与
 * {@link MiteContentRemoval#REMOVED} 求交；命中即视为非 MITE 配方。该交集只作用于 {@code minecraft}，
 * 另单独排除 R196 不允许制作的 {@code mite:rusted_iron_*} 配方。
 */
public final class MiteRecipeRemoval {
	private MiteRecipeRemoval() {
	}

	/**
	 * 显式按**配方 id**剔除的 vanilla 配方（产物本身未被移除，但 R196 无该配方来源）。
	 *
	 * <p>canonical aak:5-6 registers block24 meta2 (2x2 sandstone ->4, MASONRY) and
     * meta1 (two vertical sandstone slabs ->1, MASONRY). Modern cut_sandstone is meta2
     * (BlockStateData:984); its duplicate vanilla recipe is replaced by the mite recipe.
     * RecipesMITE:325 smelts sand to regular sandstone, never sandstone to modern smooth_sandstone.
	 */
	private static final java.util.Set<String> REMOVED_RECIPES = java.util.Set.of(
			// A432: aaf:87-88 turns three wheat into flour; RecipesMITE:234-247
			// makes dough with water, and yc:1794 cooks dough into bread.
			"minecraft:bread",
			// RecipesMITE:165-171 supplies the metadata-aware snowball/thin/slab/full chain.
			"minecraft:snow", "minecraft:snow_block",
			// A509: aaf constructor/registration graph has no written-book copying recipe;
			// aaf.findMatchingRecipe also cannot repair unlike ids 386/387 into a copy.
			"minecraft:book_cloning",
			// A-340：R196 普通石头不是药水材料（yc.x 要求 d 非空）。现代 potion_awkward_stone
			// 会把粗制药水酿成 infested，canonical ni 没有该效果。
			"minecraft:brewing/potion_awkward_stone",
			// SF-0042（2026-10-25）：R196 `aak.java:10` 是「1 玻璃 → 6 玻璃板」（形状只有一格），
			// vanilla 是「6 玻璃 → 16 板」⇒ 剔除，改由 `data/mite/recipe/glass_pane_from_glass.json` 提供。
			"minecraft:glass_pane",
			// 注：`minecraft:chiseled_sandstone`（2 竖砂岩半砖 → 1）与 R196 `aak.java:6` **相同**，不再剔除（SF-0043）。
			// `minecraft:smooth_sandstone` 是熔炉配方（砂岩→平滑砂岩），R196 平滑砂岩只能由 `aak.java:5`
			// （2×2 砂岩 → 4）取得 ⇒ 仍然剔除。
			"minecraft:smooth_sandstone",
            "minecraft:cut_sandstone",
			// ——— SF-0028/0029/0030/0031/0038（2026-10-25）：R196 的这五条食品/种子配方与 vanilla 不同 ———
			// ① 饼干：canonical `aaa.java:4-7` 四条无序（面团/面粉+水碗 + 可可豆/巧克力，产 4）；
			//    vanilla 是「小麦横排 ×2 + 可可豆 → 8」⇒ 剔除，改由 `data/mite/recipe/cookie_*.json` 提供。
			"minecraft:cookie",
			// ② 蛋糕：canonical `RecipesMITE:197/218` 无序（面粉 + 糖 + 蛋 + 奶碗或奶桶，产 1）；
			//    vanilla 是九格有序三奶桶三小麦 ⇒ 剔除。
			"minecraft:cake",
			// ③ 岩浆膏：canonical `aaa.java:13` = 烈焰粉 + 绿色黏液球（`yc.aO` subtype 0）；
			//    vanilla 用 `slime_ball`（任意色）⇒ 剔除。
			"minecraft:magma_cream",
			// ④ 南瓜种子：canonical `aaa.java:9` 一南瓜 → 1 种子；vanilla 产 4 ⇒ 剔除。
			"minecraft:pumpkin_seeds",
			// ⑤ 西瓜种子：canonical `aaa.java:8` 四片西瓜（`yc.bh` 食物件）→ 1 种子；vanilla 用四个西瓜方块 ⇒ 剔除。
			"minecraft:melon_seeds",
			// ② 金属块拆回锭：R196 `ItemIngot` 只有「9 粒 → 1 锭」(ItemIngot.java:4 + item_recipes:206/320/333…),
			// SF-0051 更正：canonical 有该反式（`aae.java:42-49` 对每条 `a.length` 登记 `var4`(9锭) 由 1 块合成）。
			// SF-0051（2026-10-25）：撤销本行剔除 —— canonical `aae.java:18-24` 确有「1 块 → 9 锭」正反式，
			// 旧结论源于 item_recipes dump 未含反式生成配方。
			// ③ 染色硬化黏土（F-0325 Option A，主窗 2026-10-27 裁决）：canonical `zy.java:6` 是
			//    `aqz.cD`（硬化黏土，`aqz.java:207 = new aqz(172, akc.hardened_clay, ...)`，现代
			//    `minecraft:terracotta`）8 个 + `yc.aY`（染料单物品 16 meta）→ `aqz.cA`（染色黏土，
			//    `aqz.java:201 = new ann(159, akc.hardened_clay, ...)`，现代 `minecraft:<color>_terracotta`）
			//    8 个，`setSkillset(FINE_ARTS)`。现代同名配方形状相同但**无门**；按「羊毛/地毯同策略」
			//    统一改由本仓库 canonical 配方提供 ⇒ 下面 16 条入列剔除，对应
			//    `data/mite/recipe/<color>_terracotta_from_dye.json`（16 个，`###/#X#/###` + 8 原色）。
			//    注：R196 无「染色黏土 → 原色黏土」反式，现代 `minecraft:terracotta` 自身不入列。
			"minecraft:white_terracotta",
			"minecraft:orange_terracotta",
			"minecraft:magenta_terracotta",
			"minecraft:light_blue_terracotta",
			"minecraft:yellow_terracotta",
			"minecraft:lime_terracotta",
			"minecraft:pink_terracotta",
			"minecraft:gray_terracotta",
			"minecraft:light_gray_terracotta",
			"minecraft:cyan_terracotta",
			"minecraft:purple_terracotta",
			"minecraft:blue_terracotta",
			"minecraft:brown_terracotta",
			"minecraft:green_terracotta",
			"minecraft:red_terracotta",
			"minecraft:black_terracotta",
			// ——— F-0325（2026-10-27）：R196 染色体系是**单物品 16 meta**（`yc.aY`），不是现代那 16 个染料物品 ———
			// canonical `zy.java:1-39` 共 69 条：`zy:4` 羊毛染色 16、`zy:6` 染色黏土 16、`zy:10-16` 花→染料 7、
			// `zy:17` 骨→骨粉、`zy:18-33` 混色 13、`zy:35-37` 地毯 16。
			// 1.6.4 `yc.aY` meta：0=墨囊、1=玫瑰红、2=仙人掌绿、3=可可豆、4=青金石、5=紫、6=青、7=淡灰、8=灰、
			// 9=粉、10=黄绿、11=蒲公英黄、12=淡蓝、13=品红、14=橙、15=骨粉 ⇒ R196 **没有**下面四条「物品→染料」
			// 转化（`aaf.java` 全文仅 `:29` 一处 `yc.aY`，而且是书+墨囊，本身走 FINE_ARTS 门）。
			"minecraft:black_dye",
			"minecraft:blue_dye",
			"minecraft:brown_dye",
			"minecraft:white_dye",
			// 注：`minecraft:green_dye`（26.3 = 熔炉「仙人掌 → 绿染料」）**不得剔除** —— canonical
			// `RecipesMITE.java:329 furnace_recipes.addSmelting(aqz.ba.cF, new ye(yc.aY, 1, 2))`
			// 就是「仙人掌 → 仙人掌绿（`yc.aY` meta2）」，与 26.3 该条完全同义（`zy` 只是 FINE_ARTS
			// 工作台配方表，熔炉配方在 `RecipesMITE.addFurnaceRecipes` 里）。
			// 花/植物→染料：canonical `zy:10-16` **只**有 7 条（蒲公英→黄 `zy:10`、玫瑰→红 `zy:11`、
			// 兰花→淡蓝 `zy:12`、葱→品红 `zy:13`、橙郁金香→橙 `zy:14`、粉郁金香→粉 `zy:15`、雏菊→淡灰 `zy:16`），
			// 现代其余 20 条单物品来源 R196 均无 ⇒ 剔除（对应的 7 条现代配方保留，只等 FINE_ARTS 门）。
			"minecraft:black_dye_from_wither_rose",
			"minecraft:blue_dye_from_cornflower",
			"minecraft:cyan_dye_from_pitcher_plant",
			"minecraft:gray_dye_from_closed_eyeblossom",
			"minecraft:light_gray_dye_from_azure_bluet",
			"minecraft:light_gray_dye_from_white_tulip",
			"minecraft:magenta_dye_from_lilac",
			"minecraft:orange_dye_from_open_eyeblossom",
			"minecraft:orange_dye_from_torchflower",
			"minecraft:pink_dye_from_cactus_flower",
			"minecraft:pink_dye_from_peony",
			"minecraft:pink_dye_from_pink_petals",
			"minecraft:red_dye_from_beetroot",
			"minecraft:red_dye_from_rose_bush",
			"minecraft:red_dye_from_tulip",
			"minecraft:white_dye_from_lily_of_the_valley",
			"minecraft:yellow_dye_from_golden_dandelion",
			"minecraft:yellow_dye_from_sunflower",
			"minecraft:yellow_dye_from_wildflowers",
			"minecraft:lime_dye_from_smelting",
			// 羊毛染色：canonical `zy:4` = `dye(meta) + 白羊毛 → 羊毛(meta)`（只此一条形状，来源是**白羊毛**），
			// 现代 `dye_<color>_wool` 是「染料 + 任意同色/异色羊毛自染」（含 `dye_white_wool` 的漂白），
			// R196 无漂白、也无 dye 物品 ⇒ 16 条全部剔除；canonical 那条改由
			// `data/mite/recipe/<color>_wool_from_dye.json` 提供（16 个，含 `zy:4` var2=15 的骨粉+白羊毛退化条）。
			"minecraft:dye_white_wool",
			"minecraft:dye_orange_wool",
			"minecraft:dye_magenta_wool",
			"minecraft:dye_light_blue_wool",
			"minecraft:dye_yellow_wool",
			"minecraft:dye_lime_wool",
			"minecraft:dye_pink_wool",
			"minecraft:dye_gray_wool",
			"minecraft:dye_light_gray_wool",
			"minecraft:dye_cyan_wool",
			"minecraft:dye_purple_wool",
			"minecraft:dye_blue_wool",
			"minecraft:dye_brown_wool",
			"minecraft:dye_green_wool",
			"minecraft:dye_red_wool",
			"minecraft:dye_black_wool",
			// 地毯染色：canonical `zy:35-37` = `2×羊毛(meta) → 3×地毯(meta)`，**没有**「白地毯 + 染料」这条；
			// 现代的 `dye_<color>_carpet` 全是白/杂色地毯 + 染料 ⇒ 16 条剔除（现代 `<color>_carpet`
			// 的 2 羊毛 → 3 地毯与 canonical `zy:36` 相同，保留）。
			"minecraft:dye_white_carpet",
			"minecraft:dye_orange_carpet",
			"minecraft:dye_magenta_carpet",
			"minecraft:dye_light_blue_carpet",
			"minecraft:dye_yellow_carpet",
			"minecraft:dye_lime_carpet",
			"minecraft:dye_pink_carpet",
			"minecraft:dye_gray_carpet",
			"minecraft:dye_light_gray_carpet",
			"minecraft:dye_cyan_carpet",
			"minecraft:dye_purple_carpet",
			"minecraft:dye_blue_carpet",
			"minecraft:dye_brown_carpet",
			"minecraft:dye_green_carpet",
			"minecraft:dye_red_carpet",
			"minecraft:dye_black_carpet",
			// 中-多余配方（2026-11-11）：R196 aaf/aak/RecipesMITE 无命名牌、苔石、苔石砖、錾制石砖配方
			// （aqz.at 苔石仅作 aaf:32 原料；aqz.br 只有 aak:9 的 2×2 石→2 石砖）⇒ 剔除。
			"minecraft:name_tag",
			"minecraft:mossy_cobblestone_from_vine",
			"minecraft:mossy_cobblestone_from_moss_block",
			"minecraft:mossy_stone_bricks_from_vine",
			"minecraft:mossy_stone_bricks_from_moss_block",
			"minecraft:chiseled_stone_bricks");

	public static boolean isRustedIronRecipe(Identifier id) {
		return "mite".equals(id.getNamespace()) && id.getPath().startsWith("rusted_iron_");
	}

	public static boolean isRemovedRecipe(RecipeHolder<?> holder) {
		if (holder == null) {
			return false;
		}

		Identifier id = holder.id().identifier();
		if (isRustedIronRecipe(id)) {
			return true;
		}

		if (!"minecraft".equals(id.getNamespace())) {
			return false;
		}

		return REMOVED_RECIPES.contains(id.toString())
				|| MiteContentRemoval.REMOVED.contains("minecraft:" + id.getPath());
	}
}
