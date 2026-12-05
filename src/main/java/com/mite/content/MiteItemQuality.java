package com.mite.content;

import java.util.Map;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * R196 每物品品质上限与「是否可带品质」。
 *
 * <p>canonical：
 * <ul>
 *   <li>{@code yc.hasQuality:1288-1290} 基类 false；工具 {@code xj:267}、护甲 {@code wh:248}、武器 {@code wp:179} 为 true。</li>
 *   <li>{@code yc.getMaxQuality:1337-1354}：单材质 → 该材质 {@code getMaxQuality()}（{@code akc.EnumEquipmentMaterial.max_quality}）；
 *       多材质 → {@code lowest_max_quality}（若低于 average）否则 {@code highest_max_quality}。</li>
 *   <li>{@code yc.getDefaultQuality:1356-1358} = {@code min(getMaxQuality(), average)}。</li>
 * </ul>
 *
 * <p>R196 {@code EnumEquipmentMaterial.max_quality}：leather fine、wood fine、flint fine、obsidian fine、
 * rusted_iron poor、copper excellent、silver excellent、gold superb、iron masterwork、ancient_metal masterwork、
 * mithril legendary、adamantium legendary、netherrack average、glass average、quartz fine、emerald excellent、diamond superb。
 *
 * <p><b>登记（未完成）</b>：端口以物品 id 的材质前缀/类型后缀近似 R196 的类与材质表；多材质物品（如
 * 工具台/门）未建模（端口此类物品一般不参与合成品质门）。
 */
public final class MiteItemQuality {
	private MiteItemQuality() {
	}

	/** R196 {@code EnumEquipmentMaterial.max_quality}（材质名 → 上限品质）。 */
	private static final Map<String, MiteQuality> MATERIAL_MAX_QUALITY = Map.ofEntries(
			Map.entry("leather", MiteQuality.FINE),
			Map.entry("wood", MiteQuality.FINE),
			Map.entry("flint", MiteQuality.FINE),
			Map.entry("obsidian", MiteQuality.FINE),
			Map.entry("rusted_iron", MiteQuality.POOR),
			Map.entry("copper", MiteQuality.EXCELLENT),
			Map.entry("silver", MiteQuality.EXCELLENT),
			Map.entry("gold", MiteQuality.SUPERB),
			Map.entry("iron", MiteQuality.MASTERWORK),
			Map.entry("ancient_metal", MiteQuality.MASTERWORK),
			Map.entry("mithril", MiteQuality.LEGENDARY),
			Map.entry("adamantium", MiteQuality.LEGENDARY),
			Map.entry("netherrack", MiteQuality.AVERAGE),
			Map.entry("glass", MiteQuality.AVERAGE),
			Map.entry("quartz", MiteQuality.FINE),
			Map.entry("emerald", MiteQuality.EXCELLENT),
			Map.entry("diamond", MiteQuality.SUPERB));

	/** R196 可带品质的装备类型后缀（工具 xj / 护甲 wh / 武器 wp）。 */
	private static final Set<String> QUALITY_TYPES = Set.of(
			// 工具
			"pickaxe", "shovel", "hatchet", "axe", "hoe", "mattock", "scythe", "knife", "shears",
			// 武器
			"sword", "dagger", "battleaxe", "warhammer", "cudgel", "club", "bow",
			// 护甲
			"helmet", "chestplate", "leggings", "boots");

	/** R196 {@code yc.hasQuality()}（近似：MITE 材质前缀 + 装备类型后缀；原版铁/钻石/皮革/金 工具护甲）。 */
	public static boolean hasQuality(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return false;
		}

		String path = id.getPath();

		if ("mite".equals(id.getNamespace())) {
			// 链甲（R196 wh:19/248：`{material}_{type}_chain` 仍 hasQuality=true）；剥 `_chain` 后缀取类型，
			// 使 `copper_helmet_chain` → 类型 `helmet`（R196 wh 全族 hasQuality=true）。`copper_chain`（材料链组件，
			// 非 wh）剥后类型 = `copper` → 仍 false。
			String base = path.endsWith("_chain") ? path.substring(0, path.length() - "_chain".length()) : path;
			String type = base.substring(base.lastIndexOf('_') + 1);
			return materialOf(path) != null && QUALITY_TYPES.contains(type);
		}

		if ("minecraft".equals(id.getNamespace())) {
			// 原版装备：iron/diamond/golden/leather/chainmail + 装备类型
			// （canonical：`yc.h/i/j/s/R` = 原版 `iron_*`；`yc.I/J/K/L/T` = 原版 `golden_*`（`akc.gold`）；
			//   `yc:47-50` `*ChainIron` = 原版 `chainmail_*`（材质 `akc.f` 铁）；`yc.d` = 木（`wooden_*`））
			for (String material : new String[] {"iron", "diamond", "golden", "leather", "chainmail", "wooden", "stone"}) {
				if (path.startsWith(material + "_")) {
					return QUALITY_TYPES.contains(path.substring(material.length() + 1));
				}
			}
		}

		return false;
	}

	/** R196 {@code yc.getMaxQuality()}（端口近似：单材质 → 该材质上限）。 */
	public static MiteQuality maxQuality(ItemStack stack) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return null;
		}

		String material = materialOf(id.getPath());

		return material == null ? null : MATERIAL_MAX_QUALITY.getOrDefault(material, MiteQuality.AVERAGE);
	}

	/** R196 {@code yc.getDefaultQuality()} = {@code min(getMaxQuality(), average)}。 */
	public static MiteQuality defaultQuality(ItemStack stack) {
		MiteQuality max = maxQuality(stack);

		return max == null ? null : MiteQuality.getLowest(max, MiteQuality.AVERAGE);
	}

	/**
	 * 从端口物品路径解析材质名（如 {@code mithril_pickaxe} → {@code mithril}）。
	 *
	 * <p>2026-10-13 崩溃/缺口修复：补两处 canonical 映射——
	 * {@code chainmail_*} → `iron`（canonical {@code yc:47-50} `*ChainIron`，材质 `akc.f` 铁；此前缺失 ⇒
	 * `maxQuality` 为 null，dump 与铁砧/合成品质均受影响）、{@code wooden_*} → `wood`（canonical `yc.d`=木，
	 * 材质表键为 `wood`，而物品前缀是 `wooden` ⇒ 此前不匹配）。
	 */
	private static String materialOf(String path) {
		if (path.startsWith("chainmail_")) {
			return "iron";
		}

		// yc.I/J/K/L/T use akc.gold; modern registry spells this prefix golden_.
		if (path.startsWith("golden_")) {
			return "gold";
		}

		if (path.startsWith("wooden_")) {
			return "wood";
		}

		for (String material : MATERIAL_MAX_QUALITY.keySet()) {
			if (path.startsWith(material + "_")) {
				return material;
			}
		}

		return null;
	}
}
