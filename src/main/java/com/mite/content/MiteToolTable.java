package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.HashMap;
import java.util.Map;

/**
 * MITE R149：工具台按材质分级，合成金属物品需要足够硬度的工具台。
 *
 * <p>出处：{@code arv.java}（工具台材质顺序）、{@code RecipeHelper.java:72-110}
 * （给配方记录所需材质）、{@code awy.java:189} / {@code bex.java:512}
 * （合成时比较 {@code required.durability > table.durability} 则禁止）。
 * 粒/锭的相互转化是例外（更新日志 R149 第 7 条）。
 *
 * <p>材质耐久取自 {@code EnumEquipmentMaterial.durability}：
 * 燧石 1、黑曜石 2、铜/银/金 4、铁 8、古金属 16、秘银 64、艾德曼 256。
 */
public final class MiteToolTable {
	private MiteToolTable() {
	}

	public static final int FLINT = 1;
	public static final int OBSIDIAN = 2;
	public static final int COPPER = 4;
	public static final int SILVER = 4;
	public static final int GOLD = 4;
	public static final int IRON = 8;
	public static final int ANCIENT_METAL = 16;
	public static final int DIAMOND = 16;
	public static final int MITHRIL = 64;
	public static final int ADAMANTIUM = 256;

	private static final Map<String, Integer> MATERIAL_TIER = Map.of(
			"copper", COPPER,
			"silver", SILVER,
			"gold", GOLD,
			"iron", IRON,
			"ancient_metal", ANCIENT_METAL,
			"mithril", MITHRIL,
			"adamantium", ADAMANTIUM);

	private static final int[] TIER_ORDER = {FLINT, COPPER, IRON, ANCIENT_METAL, MITHRIL, ADAMANTIUM};

	private static final Map<Block, Integer> BLOCK_TIER = new HashMap<>();

	public static void register(String name, int tier) {
		Block block = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("mite", name));

		if (block != null) {
			BLOCK_TIER.put(block, tier);
		}
	}

	/** arv:73-79: recover the log component. The unified flint table uses oak. */
	public static ItemStack getBlockComponent(ItemStack input) {
		if (input.isEmpty()) return ItemStack.EMPTY;
		Identifier id = BuiltInRegistries.ITEM.getKey(input.getItem());
		if (id == null || !"mite".equals(id.getNamespace())) return ItemStack.EMPTY;
		return switch (id.getPath()) {
			case "tool_table_flint", "tool_table_obsidian" -> new ItemStack(net.minecraft.world.item.Items.OAK_LOG);
			case "tool_table_obsidian_spruce" -> new ItemStack(net.minecraft.world.item.Items.SPRUCE_LOG);
			case "tool_table_obsidian_birch" -> new ItemStack(net.minecraft.world.item.Items.BIRCH_LOG);
			case "tool_table_obsidian_jungle" -> new ItemStack(net.minecraft.world.item.Items.JUNGLE_LOG);
			default -> ItemStack.EMPTY;
		};
	}

	/** 工具台方块对应的硬度；-1 表示不是 MITE 工具台。 */
	public static int tierOf(Block block) {
		return BLOCK_TIER.getOrDefault(block, -1);
	}

	/** 当前打开菜单所用的工具台硬度；-1 表示不是工具台（如普通合成台/背包 2x2）。 */
	public static int currentTier(Player player) {
		if (player.containerMenu instanceof MiteCraftingTier menu) {
			return menu.mite$getToolTableTier();
		}

		return -1;
	}

	/** 合成该产物所需的最低工具台硬度；-1 表示无要求（**无配方上下文**；桶豁免需见 {@link #requiredTier(ItemStack, boolean)}）。 */
	public static int requiredTier(ItemStack output) {
		return requiredTier(output, false);
	}

	/**
	 * 合成该产物所需的最低工具台硬度；-1 表示无要求。
	 *
	 * @param recipeHasVesselComponent 当前匹配配方是否含已证 vessel（桶）组件；对应 canonical
	 *        {@code RecipeHelper.java:84} 的 {@code hasAsComponent(recipe, wr.class)}。无配方上下文时传 {@code false}（不豁免）。
	 */
	public static int requiredTier(ItemStack output, boolean recipeHasVesselComponent) {
		if (output.isEmpty()) {
			return -1;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(output.getItem());

		if (id == null) {
			return -1;
		}

		String namespace = id.getNamespace();
		String path = id.getPath();

		// RecipeHelper:75-109：燧石工具不含金属，且不是木板/工具台，无工具台硬度门。
		if ("mite".equals(namespace) && java.util.Set.of("flint_hatchet", "flint_knife", "flint_shovel", "flint_axe").contains(path)) return -1;

		// 粒/锭相互转化、金属小刀是例外（RecipeHelper.java:76-82）。
		if (path.endsWith("_ingot") || path.endsWith("_nugget") || path.endsWith("_knife")) {
			return -1;
		}

		// R196 wr 桶（RecipeHelper.java:84）：**仅当配方含 vessel 组件**时才豁免；
		// 否则按 getHardestMetalMaterial()（现代铁桶 → 铁 akc.f，wr.java:4/yc.java:66）要求工具台硬度。
		if (MiteVessels.isVessel(output)) {
			return recipeHasVesselComponent ? -1 : MiteVessels.metalTier(output);
		}
		// yi牛奶桶不是wr精确类豁免，但仍含原桶金属。
		if (output.is(net.minecraft.world.item.Items.MILK_BUCKET)) return IRON;
		if (output.getItem() instanceof MiteAncientMetalBucket bucket) return bucket.metal().tier();

		// R196 炼药锅（anj extends aqz，构造器材质 akc.f=铁，anj.java:9）：非 ingot/knife/wr 例外，
		// 需 getHardestMetalMaterial() → 铁。原实现的无条件 cauldron 豁免无 canonical 依据，已移除。
		if ("minecraft".equals(namespace) && path.equals("cauldron")) {
			return IRON;
		}

		// 木板：MITE RecipeHelper.java:89-90 要求任意工具台（akc.d=0.5）。
		if (path.endsWith("_planks")) {
			return FLINT;
		}

		if ("mite".equals(namespace)) {
			if (path.startsWith("tool_table_")) {
				Integer material = MATERIAL_TIER.get(path.substring("tool_table_".length()));
				return material == null ? -1 : nextStrongestBelow(material);
			}

			for (Map.Entry<String, Integer> entry : MATERIAL_TIER.entrySet()) {
				String material = entry.getKey();

				if (path.equals(material) || path.startsWith(material + "_")) {
					return entry.getValue();
				}
			}

			return -1;
		}

		// 原版金属制品：MITE 保留了铁/金/铜/钻石的工具、护甲与块（RecipeHelper 与命名空间无关）。
		if ("minecraft".equals(namespace)) {
			// A434: canonical aot:11-15, yc:69/83-88/172-173, xw:2-4, aqz:186-187.
			// These retained native names do not carry a material prefix; do not infer from ingredients.
			switch (path) {
				case "clock", "light_weighted_pressure_plate":
					return GOLD;
				case "hopper", "compass", "flint_and_steel", "minecart", "chest_minecart",
						"furnace_minecart", "tnt_minecart", "hopper_minecart", "heavy_weighted_pressure_plate":
					return IRON;
			}
			if (path.startsWith("iron_") || path.startsWith("chainmail_")) {
				return IRON;
			}

			if (path.startsWith("gold_") || path.startsWith("golden_")) {
				return GOLD;
			}

			if (path.startsWith("copper_")) {
				return COPPER;
			}

			if (path.startsWith("diamond_")) {
				return DIAMOND;
			}

			if (path.equals("anvil")) {
				return IRON;
			}

			if (path.equals("shears")) {
				return IRON;
			}
		}

		return -1;
	}

	/** 比给定硬度低的最近一档；MITE 明确排除黑曜石（RecipeHelper.java:97-107）。 */
	private static int nextStrongestBelow(int tier) {
		int best = -1;

		for (int candidate : TIER_ORDER) {
			if (candidate < tier && candidate > best) {
				best = candidate;
			}
		}

		return best;
	}
}
