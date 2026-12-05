package com.mite.content;

import java.util.List;
import java.util.Set;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * R196 技能集（skillset）判定：合成品质、铁砧修理、熔炉熔炼三处的技能门控来源。
 *
 * <p>canonical：
 * <ul>
 *   <li><b>合成默认技能集</b> {@code aaf.getDefaultSkillsetForItem:438-446}：
 *       {@code hasMaterial(akc.d, true)}(独占木) → {@code CARPENTRY}；否则 {@code containsCrystal()} → {@code FINE_ARTS}；
 *       否则 {@code containsRockyMineral()} → {@code MASONRY}；否则 {@code containsMetal()} → {@code BLACKSMITHING}；否则 {@code 0}。
 *       （{@code xj:16-18} 会给带木柄的工具补 {@code akc.d} 材质，故金属/燧石工具材质列表 = [主材质, wood]，
 *       非「独占木」，判定落到金属/岩石分支——端口以**主材质前缀**单材质近似，结果等价。）</li>
 *   <li><b>修理技能集</b> {@code xj:27-31}（工具/武器：独占木→CARPENTRY、岩石→MASONRY、金属→BLACKSMITHING、否则 null）、
 *       {@code wh:27}（护甲：金属→BLACKSMITHING、否则 null）、{@code wp:21}（弓：强化材质金属→ARCHERY+BLACKSMITHING、否则 ARCHERY）、
 *       {@code xv:14}（鱼竿→FISHING）、{@code xw:8}（打火石→-1/null）。{@code yx:shears} 未设置 → null。</li>
 *   <li><b>熔炼技能集</b> {@code asg.getSkillsetsThatCanSmelt:228-250}：{@code xx}(食物)→FOOD_PREPARATION；
 *       {@code yc.aK}(黏土球)→MASONRY；方块物品：sand/clay/netherrack→MASONRY、矿石({@code apr}/{@code aqc})→MINING；否则 null。</li>
 * </ul>
 *
 * <p>canonical 材质分类（{@code akc} 定义）：木 {@code akc.d}；晶体 {@code akc.s}glass（{@code setRockyMineral(true)}）；
 * 岩石矿物 flint/stone/obsidian/netherrack/quartz/emerald/diamond/redstone/lapis_lazuli（+glass）；金属
 * rusted_iron/copper/silver/gold/iron/ancient_metal/mithril/adamantium（{@code akc.setMetal} 恒置 {@code is_metal=true}）。
 *
 * <p><b>登记（适配/未建模）</b>：① 端口以物品 id 的材质前缀 + 类型后缀近似 R196 的类/材质表（多材质物品未建模）；
 * ② 未建 recipe→skillset 的**显式覆盖表**（R196 少数配方在 {@code aaf.addRecipes} 以 {@code skillset_override} 覆盖，
 * 如方块拆解 {@code aae}、木门/工作台等；端口这些产物多为非品质物，{@link MiteCraftingQuality#qualityRange} 直接返回
 * {@code {0,0}}，门控不生效，故不影响品质玩法）；③ 熔炼以现代 {@code DataComponents.FOOD} 近似 {@code xx}、
 * 以 {@code BlockTags.ORES} 近似 {@code apr}/{@code aqc}。
 */
public final class MiteSkillsets {
	private MiteSkillsets() {
	}

	/** R196 {@code akc} 材质行为分类。 */
	private enum MaterialClass {
		WOOD, CRYSTAL, ROCKY_MINERAL, METAL, LEATHER, OTHER, NONE;
	}

	private static final List<String> METAL_MATERIALS = List.of(
			"rusted_iron", "copper", "silver", "gold", "iron", "ancient_metal", "mithril", "adamantium");

	private static final List<String> ROCKY_MATERIALS = List.of(
			"flint", "stone", "obsidian", "netherrack", "quartz", "emerald", "diamond", "redstone", "lapis_lazuli");

	/** R196 {@code xj} 子类（工具 + 武器）：类型后缀。 */
	private static final Set<String> TOOL_TYPES = Set.of(
			"pickaxe", "axe", "shovel", "hoe", "sword", "knife", "dagger", "battleaxe", "warhammer",
			"scythe", "hatchet", "mattock", "cudgel", "club");

	/** R196 {@code wh} 子类（护甲）：类型后缀。 */
	private static final Set<String> ARMOR_TYPES = Set.of("helmet", "chestplate", "leggings", "boots");

	private static int[] mask(MiteSkill... skills) {
		int value = 0;

		for (MiteSkill skill : skills) {
			value |= skill.bit;
		}

		return new int[] {value};
	}

	private static Identifier idOf(ItemStack stack) {
		return stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
	}

	/** R196 材质分类（命名空间 + 路径）。 */
	private static MaterialClass classify(String namespace, String path) {
		if ("minecraft".equals(namespace)) {
			if (path.startsWith("wooden_") || "wood".equals(path)) {
				return MaterialClass.WOOD;
			}

			if (path.startsWith("stone_")) {
				return MaterialClass.ROCKY_MINERAL;
			}

			if (path.startsWith("iron_") || path.startsWith("golden_") || path.startsWith("chainmail_")) {
				return MaterialClass.METAL;
			}

			if (path.startsWith("diamond_")) {
				return MaterialClass.ROCKY_MINERAL;
			}

			if (path.startsWith("leather_")) {
				return MaterialClass.LEATHER;
			}

			return MaterialClass.NONE;
		}

		if ("mite".equals(namespace)) {
			if (path.startsWith("wood_") || "wood".equals(path)) {
				return MaterialClass.WOOD;
			}

			if (path.startsWith("glass_") || "glass".equals(path)) {
				return MaterialClass.CRYSTAL;
			}

			if (path.startsWith("leather_")) {
				return MaterialClass.LEATHER;
			}

			for (String material : METAL_MATERIALS) {
				if (path.startsWith(material + "_")) {
					return MaterialClass.METAL;
				}
			}

			for (String material : ROCKY_MATERIALS) {
				if (path.startsWith(material + "_")) {
					return MaterialClass.ROCKY_MINERAL;
				}
			}
		}

		return MaterialClass.NONE;
	}

	private static MaterialClass classOf(ItemStack stack) {
		Identifier id = idOf(stack);

		return id == null ? MaterialClass.NONE : classify(id.getNamespace(), id.getPath());
	}

	/** 去掉链甲后缀，便于取「类型后缀」（{@code mite:copper_helmet_chain} → {@code copper_helmet}）。 */
	private static String stripChain(String path) {
		return path.endsWith("_chain") ? path.substring(0, path.length() - "_chain".length()) : path;
	}

	private static String typeOf(String path) {
		return path.substring(path.lastIndexOf('_') + 1);
	}

	/**
	 * R196 {@code aaf.getDefaultSkillsetForItem:438-446}：合成默认技能集。
	 * 返回 {@code {skillsetBits}}，无技能返回 {@code null}（对应 canonical {@code setSkillset(0)}）。
	 */
	public static int[] defaultSkillsetFor(ItemStack stack) {
		int[] override = recipeSkillsetOverride(stack);

		if (override != null) {
			return override;
		}

		return switch (classOf(stack)) {
			case WOOD -> mask(MiteSkill.CARPENTRY);
			case CRYSTAL -> mask(MiteSkill.FINE_ARTS);
			case ROCKY_MINERAL -> mask(MiteSkill.MASONRY);
			case METAL -> mask(MiteSkill.BLACKSMITHING);
			default -> null;
		};
	}

	/**
	 * 产物口径的 FINE_ARTS 门（canonical `zy.java:3-37` `RecipesDyes`：除 `zy:17` 骨→骨粉外全部
	 * `setSkillset(Skill.FINE_ARTS.id)`）。R196 每种被门覆盖的产物只有 zy 这一处来源，故按产物 id 加门等价。
	 * 白染料不在集合内——R196 的 meta 15 就是骨粉本身（没有「白染料」这个物品），`zy:17` 明确无门。
	 */
	private static final java.util.Set<String> R196_FINE_ARTS_OUTPUTS = java.util.Set.of(
			// zy:4 染色羊毛
			"white_wool", "orange_wool", "magenta_wool", "light_blue_wool", "yellow_wool", "lime_wool",
			"pink_wool", "gray_wool", "light_gray_wool", "cyan_wool", "purple_wool", "blue_wool",
			"brown_wool", "green_wool", "red_wool", "black_wool",
			// zy:6 染色黏土（现代 <color>_terracotta）
			"white_terracotta", "orange_terracotta", "magenta_terracotta", "light_blue_terracotta",
			"yellow_terracotta", "lime_terracotta", "pink_terracotta", "gray_terracotta",
			"light_gray_terracotta", "cyan_terracotta", "purple_terracotta", "blue_terracotta",
			"brown_terracotta", "green_terracotta", "red_terracotta", "black_terracotta",
			// zy:35-37 地毯
			"white_carpet", "orange_carpet", "magenta_carpet", "light_blue_carpet", "yellow_carpet",
			"lime_carpet", "pink_carpet", "gray_carpet", "light_gray_carpet", "cyan_carpet",
			"purple_carpet", "blue_carpet", "brown_carpet", "green_carpet", "red_carpet", "black_carpet",
			// zy:10-16 花→染料 + zy:18-33 混色：canonical 有门的**产物染料只有这 11 色**（按 dye metadata 逐行核）：
			// 11 yellow(zy:10) / 1 red(zy:11) / 12 light_blue(zy:12,25) / 13 magenta(zy:13,28-32) /
			// 14 orange(zy:14,19,33) / 9 pink(zy:15,18) / 7 light_gray(zy:16,22,23) / 10 lime(zy:20) /
			// 8 gray(zy:21) / 6 cyan(zy:26) / 5 purple(zy:27)。
			// 未列入（R196 无带门的**合成产物**来源，加门即放宽/收紧 R196）：
			// 15 white = 骨粉本体，zy:17 明确无门；0 black = 仅战利品/实体掉落（rz:39-40、sc:63）；
			// 2 green = 仅熔炼仙人掌（RecipesMITE:329，无 skillset）；3 brown = 仅可可豆（aaa:4,6 作输入）。
			// 4 blue 例外：其唯一带门来源是 aae:27「青金石块 → 9 蓝染料」= MASONRY|FINE_ARTS 组合，见下方 count==9 支。
			"purple_dye", "cyan_dye", "light_gray_dye", "gray_dye", "pink_dye", "lime_dye",
			"yellow_dye", "light_blue_dye", "magenta_dye", "orange_dye", "red_dye");
	/**
	 * R196 {@code RecipesMITE.setSkillset} **显式覆盖**子集（覆盖优先于 {@link #defaultSkillsetFor} 的 `classOf` 默认；
	 * canonical：{@code aaf.addRecipes} 先 {@code setSkillset(...)} 再按物品派生默认）。
	 *
	 * <p><b>已落子集（结果物品 id → 技能集）</b>：
	 * <ul>
	 *   <li>铁砧族（`copper/silver/gold/iron/mithril/adamantium/ancient_metal_anvil`）→ {@code BLACKSMITHING}（{@code RecipesMITE:189-196}）；</li>
	 *   <li>熔炉族（`furnace_hardened_clay/sandstone/obsidian/netherrack`）→ {@code MASONRY}（{@code RecipesMITE:185-188}）；</li>
	 *   <li>`cheese` → {@code BREWING}（{@code RecipesMITE:198}）。</li>
	 * </ul>
	 * <b>未落</b>：R196 共 45 条 {@code setSkillset}（`RecipesMITE`/`aae`），余者（砂岩台阶/雪/玻璃/部分 `yc` 物）待逐条核 R196 结果物品↔端口 id 后补（见 `MAINLINE-13-RECIPE-REACHABILITY-AUDIT.md` §9-10）。
	 */
	private static int[] recipeSkillsetOverride(ItemStack stack) {
		Identifier id = idOf(stack);

		if (id == null) {
			return null;
		}

		// SF-0050（canonical `aae.java:31,45-47` + `aaf.java:224-225`）：单格通配石英块 → 4 石英晶体，
		// 显式保留 MASONRY|FINE_ARTS 组合技能（端口此前完全缺该配方，见 data/mite/recipe/quartz_from_*.json）。
		if ("minecraft".equals(id.getNamespace()) && "quartz".equals(id.getPath())) {
			return mask(MiteSkill.MASONRY, MiteSkill.FINE_ARTS);
		}

        // aaf:35,38,47,73-75,107-111,119-121,128-130 and aak:11.
        if ("minecraft".equals(id.getNamespace())) {
            // aae:27 {aqz.T, new ye(yc.aY, 9, 4), MASONRY|FINE_ARTS}：青金石块 → 9 蓝染料是**组合**技能，
            // 不能并进上面的单 FINE_ARTS 集合（否则只练 FINE_ARTS 即可拆块，属放宽）。
            if ("blue_dye".equals(id.getPath()) && stack.getCount() == 9) {
                return mask(MiteSkill.MASONRY, MiteSkill.FINE_ARTS);
            }

            // zy:4 / zy:6 / zy:35-37 / zy:10-16 / zy:18-33 —— 产物口径 FINE_ARTS 门。
            if (R196_FINE_ARTS_OUTPUTS.contains(id.getPath())) {
                return mask(MiteSkill.FINE_ARTS);
            }
            return switch (id.getPath()) {
                // RecipesMITE:173：8 黑曜石（aqz.au，aqz:89 apq(49)）+ 1 末影之眼（yc.bC）→ 末影箱（aqz.bX，aqz:169 aod(130)），MASONRY。
                case "ender_chest" -> mask(MiteSkill.MASONRY);
                // aak:5-6: block24 metadata2/1, each canonical source explicitly requires MASONRY.
                case "cut_sandstone", "chiseled_sandstone" -> mask(MiteSkill.MASONRY);
                // RecipesMITE.java:172：末影珍珠（yc.bp，yc:112）+ 烈焰粉（yc.by，yc:126）→ 1 末影之眼（yc.bC，yc:130），FINE_ARTS。
                case "ender_eye" -> mask(MiteSkill.FINE_ARTS);
                case "gray_dye" -> mask(MiteSkill.FINE_ARTS); // zy:21; zy:17 bone_meal intentionally has no gate.
                case "jukebox", "note_block", "daylight_detector" -> mask(MiteSkill.CARPENTRY, MiteSkill.TINKERING);
                case "tnt", "redstone_torch", "clock", "compass", "fire_charge" -> mask(MiteSkill.TINKERING);
                case "powered_rail", "activator_rail", "detector_rail", "piston" -> mask(MiteSkill.BLACKSMITHING, MiteSkill.TINKERING);
                case "repeater", "comparator", "dispenser", "dropper", "redstone_lamp" -> mask(MiteSkill.MASONRY, MiteSkill.TINKERING);
                default -> null;
            };
        }
        if (!"mite".equals(id.getNamespace())) return null;

		String path = id.getPath();

        // RecipesMITE:159-160: both block24 metadata3 crafting sources require FINE_ARTS.
        if (path.equals("sacred_sandstone")) {
            return mask(MiteSkill.FINE_ARTS);
        }

		// SF-0049（canonical `aae.java:2-16,32,49,53,56` + `aaf.java:478-520`）：六锭拆粒 / 五源拆碎片 / 燧石拆四碎片
		// 走的是 shapeless/shaped helper，**未设 skillset** ⇒ 返回 0 位掩码（不设门），而不是落到材质默认。
		if (path.endsWith("_nugget") || path.endsWith("_shard")) {
			return new int[] {0};
		}

		if (path.endsWith("_anvil")) {
			return mask(MiteSkill.BLACKSMITHING);
		}

		if (path.equals("furnace_hardened_clay") || path.equals("furnace_sandstone")
				|| path.equals("furnace_obsidian") || path.equals("furnace_netherrack")) {
			return mask(MiteSkill.MASONRY);
		}

		// SF-0027（canonical `RecipesMITE.java:197,200,218,248-249,261-262,265-277`）：全部“备餐”类结果
		// 显式 setSkillset(FOOD_PREPARATION)。端口无对应“备餐”配方类，故按结果物品 id 直接给技能位。
		if (path.equals("chocolate") || path.startsWith("bowl_") && !path.equals("bowl")
				|| path.equals("cake") || path.equals("cookie") || path.equals("cookie_dough")) {
			return mask(MiteSkill.FOOD_PREPARATION);
		}

		// SF-0027（canonical `RecipesMITE.java:201-204`）：秘银/精金符石 = MASONRY + FINE_ARTS。
		if (path.equals("runestone_mithril") || path.equals("runestone_adamantium")) {
			return mask(MiteSkill.MASONRY, MiteSkill.FINE_ARTS);
		}

		// SF-0027（canonical `RecipesMITE.java:205`）：`yc.av`(金苹果) + `yc.bF`(经验瓶) → `new ye(yc.av,1,1)` 附魔金苹果，FINE_ARTS。
		if (path.equals("enchanted_golden_apple")) {
			return mask(MiteSkill.FINE_ARTS);
		}

		if (path.equals("cheese")) {
			return mask(MiteSkill.BREWING);
		}

		// RecipesMITE:161 黑曜石台阶 → MASONRY；RecipesMITE:125-126 绿宝石附魔台 → MASONRY + FINE_ARTS。
		if (path.equals("obsidian_slab")) {
			return mask(MiteSkill.MASONRY);
		}

		if (path.equals("emerald_enchanting_table")) {
			return mask(MiteSkill.MASONRY, MiteSkill.FINE_ARTS);
		}

		// aam:49-52：弓族配方 bowMithril / bowAncientMetal 以 setSkillset 显式覆盖为 ARCHERY + BLACKSMITHING。
		if (path.equals("mithril_bow") || path.equals("ancient_metal_bow")) {
			return mask(MiteSkill.ARCHERY, MiteSkill.BLACKSMITHING);
		}

		return null;
	}

	/**
	 * R196 {@code xj:27-31} / {@code wh:27} / {@code wp:21} / {@code xv:14} / {@code xw:8}：
	 * 铁砧修理技能集。非上述类（含 {@code yx:shears} 与打火石）返回 {@code null}（不设门）。
	 */
	public static int[] repairSkillsetFor(ItemStack stack) {
		Identifier id = idOf(stack);

		if (id == null) {
			return null;
		}

		String namespace = id.getNamespace();
		String path = id.getPath();

		// wp（弓）：强化材质金属 → ARCHERY + BLACKSMITHING；否则 ARCHERY。
		if ("bow".equals(path) || path.endsWith("_bow")) {
			return classify(namespace, path) == MaterialClass.METAL
					? mask(MiteSkill.ARCHERY, MiteSkill.BLACKSMITHING)
					: mask(MiteSkill.ARCHERY);
		}

		// xv（鱼竿）→ FISHING。
		if ("fishing_rod".equals(path) || path.endsWith("_fishing_rod")) {
			return mask(MiteSkill.FISHING);
		}

		String normalized = stripChain(path);
		String type = typeOf(normalized);
		MaterialClass materialClass = classify(namespace, normalized);

		if (TOOL_TYPES.contains(type)) { // xj（工具/武器）
			return switch (materialClass) {
				case WOOD -> mask(MiteSkill.CARPENTRY);
				case ROCKY_MINERAL -> mask(MiteSkill.MASONRY);
				case METAL -> mask(MiteSkill.BLACKSMITHING);
				default -> null;
			};
		}

		if (ARMOR_TYPES.contains(type)) { // wh（护甲）
			return materialClass == MaterialClass.METAL ? mask(MiteSkill.BLACKSMITHING) : null;
		}

		return null;
	}

	/**
	 * R196 {@code asg.getSkillsetsThatCanSmelt:228-250}：熔炉放入技能集。
	 * 食物 → FOOD_PREPARATION；黏土球/沙/黏土/地狱岩 → MASONRY；矿石 → MINING；否则 {@code null}。
	 */
	public static int[] smeltSkillsetFor(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}

		if (stack.has(DataComponents.FOOD)) { // xx（食物）
			return mask(MiteSkill.FOOD_PREPARATION);
		}

		Identifier id = idOf(stack);

		if (Identifier.withDefaultNamespace("clay_ball").equals(id)) { // yc.aK
			return mask(MiteSkill.MASONRY);
		}

		if (stack.getItem() instanceof BlockItem blockItem) {
			var block = blockItem.getBlock();

			if (block == Blocks.SAND || block == Blocks.RED_SAND || block == Blocks.CLAY
					|| block == Blocks.NETHERRACK) { // aqz.J / anl / apm
				return mask(MiteSkill.MASONRY);
			}

			// apr / aqc：R196 判定的是**矿石方块类族**（{@code asg.java:228-250}）。
			// 26.3 的 {@code BlockTags.ORES} 只含原版矿石，模组并未提供 ores 标签数据
			// （{@code MiteBlocks.ORES} 只是普通 Map）⇒ 追加 {@code _ore} 后缀判定，
			// 否则 mite:copper/silver/mithril/adamantium_ore 在熔炉里完全不受 MINING 技能门约束。
			var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);

			if (block.defaultBlockState().is(BlockTags.ORES)
					|| (key != null && key.getPath().endsWith("_ore"))) {
				return mask(MiteSkill.MINING);
			}
		}

		return null;
	}
}
