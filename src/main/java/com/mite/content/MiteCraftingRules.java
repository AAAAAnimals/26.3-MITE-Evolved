package com.mite.content;

import com.mite.player.MitePlayerData;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * R196制作规则的纯算法适配层。
 *
 * <p>依据：{@code bex.java:487-494} 的未修正制作周期、{@code bex.java:541-549}
 * 的工具台/等级修正，以及 {@code uf.java:2399-2405} 的经验费用。
 * 这里不替现代配方臆造R196难度；调用方必须传入已由原配方链求出的difficulty。
 */public final class MiteCraftingRules {
	private MiteCraftingRules() {
	}

	/**
	 * canonical {@code wd:328}：符文石的可选结果数 = {@code item.getNumSubtypes()} = **16**
	 * （子类型 0..15；0 = 基础符文石 {@code "Nul"}，见 {@code BlockRunestone.magic_names}）。
	 */
	public static final int RUNESTONE_SUBTYPES = 16;

	/**
	 * 合成结果为符文石时的金属名（{@code mithril}/{@code adamantium}），否则 null。
	 * canonical {@code wd:249/290/328} 的 {@code item instanceof ItemRunestone} 判定。
	 */
	public static String runestoneMetal(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}

		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getKey(stack.getItem());

		if (id == null || !"mite".equals(id.getNamespace())) {
			return null;
		}

		String path = id.getPath();

		if (path.equals("runestone_mithril") || path.startsWith("runestone_mithril_")) {
			return "mithril";
		}

		if (path.equals("runestone_adamantium") || path.startsWith("runestone_adamantium_")) {
			return "adamantium";
		}

		return null;
	}

	/**
	 * 按子类型取端口符文石物品：**子类型 0 → {@code mite:runestone_<metal>}**（基础 id，{@code "Nul"}），
	 * **1..15 → {@code mite:runestone_<metal>_<n>}**；未注册者返回 {@code null}（调用方不得因此推进索引）。
	 */
	public static ItemStack runestoneSubtype(String metal, int rune) {
		if (metal == null || rune < 0 || rune >= RUNESTONE_SUBTYPES) {
			return null;
		}

		String path = rune == 0 ? "runestone_" + metal : "runestone_" + metal + "_" + rune;
		net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getOptional(net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", path)).orElse(null);
		return item == null ? null : new ItemStack(item);
	}

	/** canonical {@code wd:207-228 tryIncrementCraftingResultIndex} 的符文石分支：{@code +1 < 16} 则 +1、否则回 0。 */
	public static int nextRunestoneIndex(int index) {
		return index + 1 < RUNESTONE_SUBTYPES ? index + 1 : 0;
	}

	/** bex:487-494：保留float输入、pow(…,0.8F)、round及最低25tick边界。 */
	public static int calcUnmodifiedPeriod(float qualityAdjustedDifficulty) {
		if (qualityAdjustedDifficulty < 25.0F) {
			return 25;
		}
		return qualityAdjustedDifficulty > 100.0F
				? (int) Math.round(Math.pow(qualityAdjustedDifficulty - 100.0F, 0.8F)) + 100
				: Math.round(qualityAdjustedDifficulty);
	}

	/** CraftingResult:34-46：每高于average一个质量等级，难度乘2。 */
	public static float qualityAdjustedDifficulty(float difficulty, int qualityLevelsAboveAverage) {
		float modified = difficulty;
		for (int i = 0; i < qualityLevelsAboveAverage; i++) {
			modified *= 2.0F;
		}
		return modified;
	}

	/** uf:2399-2405：难度除5后Math.round，笨拙诅咒再乘2。 */
	public static int experienceCost(float qualityAdjustedDifficulty, boolean clumsiness) {
		int cost = Math.round(qualityAdjustedDifficulty / 5.0F);
		return clumsiness ? cost * 2 : cost;
	}

	/** bex:541-549：制作周期的工具台和等级修正，结果不低于25tick。 */
	public static int craftingPeriod(float qualityAdjustedDifficulty, boolean clumsiness,
			float craftingLevelModifier, float benchAndToolsModifier) {
		int period = calcUnmodifiedPeriod(qualityAdjustedDifficulty);
		if (clumsiness) {
			period *= 2;
		}
		return (int) Math.max(period / (1.0F + craftingLevelModifier + benchAndToolsModifier), 25.0F);
	}

	/** bex:497-538：已映射工具台材质对应的bench_and_tools_modifier。 */
	public static float benchAndToolsModifier(int tier, boolean hasMaterialRequirement) {
		// bex:498-500: non-workbench containers return before the null-material bonus.
		if (tier < 0) return 0.0F;
		if (!hasMaterialRequirement) return 0.2F;
		if (tier == MiteToolTable.FLINT || tier == MiteToolTable.OBSIDIAN) return 0.2F;
		// 铜/银/金共享 durability=4，bex:517-519 统一为0.3F。
		if (tier == MiteToolTable.COPPER || tier == MiteToolTable.SILVER || tier == MiteToolTable.GOLD) return 0.3F;
		return switch (tier) {
			case MiteToolTable.IRON -> 0.4F;
			case MiteToolTable.ANCIENT_METAL -> 0.5F;
			case MiteToolTable.MITHRIL -> 0.6F;
			case MiteToolTable.ADAMANTIUM -> 0.7F;
			default -> 0.0F;
		};
	}

	/**
	 * canonical {@code bex:507-510} 的 {@code material_to_check_tool_bench_hardness_against == null ⇒ 0.2F} 判定。
	 *
	 * <p>来源 {@code RecipeHelper:72-109}（只在配方装配时写该字段）：
	 * <ul>
	 *   <li>{@code :75-86} 金属输出（{@code containsMetal()}），但**锭 / 刀 / 含 vessel 组件的桶**三个
	 *       early return ⇒ 字段保持 null；</li>
	 *   <li>{@code :89-90} 木板 ⇒ {@code akc.d}（非 null）；{@code :91-108} 工具台 ⇒ 金属 subtype 的次强一档
	 *       （非金属 subtype ⇒ null）；</li>
	 *   <li>其余（非金属输出）⇒ null。</li>
	 * </ul>
	 *
	 * <p>端口以注册名重建同一判定（R196 {@code akc.isMetal} 家族：铁/金/铜/银/古代金属/秘银/精金；
	 * **钻石/燧石/黑曜石不是金属**）。{@code recipeHasVesselComponent} 由调用方给出；未知时传 {@code false}
	 * （等价「配方组件不含桶」）。
	 */
	public static boolean hasMaterialToCheckAgainstToolBench(ItemStack output, boolean recipeHasVesselComponent) {
		if (output.isEmpty()) {
			return false;
		}

		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(output.getItem());

		if (id == null) {
			return false;
		}

		String namespace = id.getNamespace();
		String path = id.getPath();

		// RecipeHelper:89-90：木板 → akc.d。
		if (path.endsWith("_planks")) {
			return true;
		}

		// RecipeHelper:91-108：工具台 → 其金属材料（非金属 → null）。
		if ("mite".equals(namespace) && path.startsWith("tool_table_")) {
			return containsR196Metal(namespace, path.substring("tool_table_".length()));
		}

		// RecipeHelper:76-86：金属输出的三个 early return（字段保持 null）。
		// SF-0053：七个 _nugget 在 R196 是 ItemIngot 子类（ItemNugget.java:1-6）⇒ 与锭/刀同走 early return，
		// 材料要求字段保持 null（所有工作台按 0.2 修正）；端口此前把金属粒当普通金属，低级台误获 0.3..0.7。
		if (path.endsWith("_ingot") || path.endsWith("_knife") || path.endsWith("_nugget")) {
			return false;
		}

		if (MiteVessels.isVessel(output) && recipeHasVesselComponent) {
			return false;
		}

		return containsR196Metal(namespace, path);
	}

	/** R196 {@code akc.isMetal()} 家族（不含钻石/燧石/黑曜石/矿物块）。 */
	private static boolean containsR196Metal(String namespace, String path) {
		if ("minecraft".equals(namespace)) {
			return path.startsWith("iron_") || path.startsWith("chainmail_") || path.startsWith("gold_")
					|| path.startsWith("golden_") || path.startsWith("copper_")
					|| path.equals("shears") || path.equals("anvil");
		}

		if (!"mite".equals(namespace)) {
			return false;
		}

		// 矿石物品的材料是岩石（akc 石类），不是金属（RecipeHelper:75 的 containsMetal 为 false）。
		if (path.endsWith("_ore")) {
			return false;
		}

		for (String material : new String[]{"copper", "silver", "gold", "iron", "ancient_metal", "mithril", "adamantium"}) {
			if (path.equals(material) || path.startsWith(material + "_")) {
				return true;
			}
		}

		return false;
	}

	/** A-451: audited period consumers only; RecipeHelper:84 uses CURRENT recipe's exact wr component. */
	private static boolean hasPeriodMaterialRequirement(MiteCraftingTier tier, ItemStack output) {
		var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(output.getItem());
		if (id != null) {
			switch (id.toString()) {
				case "minecraft:bucket", "mite:bucket_copper", "mite:bucket_silver", "mite:bucket_gold",
						"mite:bucket_ancient_metal", "mite:bucket_mithril", "mite:bucket_adamantium":
					return !MiteVessels.recipeHasVesselComponent(tier.mite$getMatchedRecipe());
				case "minecraft:minecart", "minecraft:chest_minecart", "minecraft:furnace_minecart",
						"minecraft:tnt_minecart", "minecraft:hopper_minecart",
						"minecraft:light_weighted_pressure_plate", "minecraft:heavy_weighted_pressure_plate":
					return true;
				default:
					break;
			}
		}
		// Non-audited outputs keep the pre-A451 adapter, including its explicit unknown/name boundaries.
		return hasMaterialToCheckAgainstToolBench(output, false);
	}

	/**
	 * canonical {@code wd.updatePlayerCrafting:299-311}：**按当前所选品质**重算持续制作的派生状态。
	 *
	 * <pre>
	 * float qad = crafting_result.getQualityAdjustedDifficulty(item_stack.getQuality());   // 按所选品质
	 * crafting_period = player.getCraftingPeriod(qad);                                     // bex:541-548（笨拙×2 + CRAFTING 等级修正）
	 * crafting_experience_cost = item.hasQuality() &amp;&amp; !quality.isAverageOrLower()
	 *                            &amp;&amp; !crafting_result.is_experience_cost_exempt
	 *                            ? player.getCraftingExperienceCost(qad) : 0;
	 * </pre>
	 *
	 * <p>The SLOT result carries explicit difficulty, fixed quality and XP exemption (CraftingResult:1-31).
	 * Material requirements use the audited fourteen-identity adapter; the empty-bucket wr exception reads
	 * only the CURRENT matched recipe. All other outputs retain the existing RecipeHelper adapter.
	 */
	public static void updatePlayerCrafting(MiteCraftingTier tier, Player player, MitePlayerData data, ItemStack result,
			MiteQuality quality, float unadjustedDifficulty) {
		MiteCraftingResult slot = tier.mite$getSlotCraftingResult();
        if (slot != null) {
            unadjustedDifficulty = slot.difficulty();
            if (slot.qualityOverride() != null) quality = slot.qualityOverride();
        }
        float qualityAdjusted = MiteCraftingQuality.getQualityAdjustedDifficulty(unadjustedDifficulty, quality);
        tier.mite$setCraftingItem(result.getItem());
		boolean clumsiness = data.mite$hasCurse(MiteCurse.CLUMSINESS, true);
		int period = craftingPeriod(qualityAdjusted, clumsiness, MiteLevel.levelModifier(player, MiteLevel.Bonus.CRAFTING),
				benchAndToolsModifier(tier.mite$getToolTableTier(), hasPeriodMaterialRequirement(tier, result)));
		tier.mite$setCraftingPeriod(period);
		boolean charged = MiteItemQuality.hasQuality(result) && quality != null && !quality.isAverageOrLower()
				&& !(slot != null ? slot.experienceCostExempt() : MiteCraftingGate.isCombineRepair(tier));
		tier.mite$setCraftingExperienceCost(
				charged ? MiteCraftingQuality.getCraftingExperienceCost(data, qualityAdjusted) : 0);
	}
}
