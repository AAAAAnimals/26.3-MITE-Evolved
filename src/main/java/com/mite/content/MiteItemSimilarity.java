package com.mite.content;

import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * R196 物品相似度（canonical {@code yc.getSimilarityToItem:1058-1078} + 各类 {@code getSimilarClasses} +
 * {@code ud.getSimilarityOfItems:69-79}）——供工单 #4 机制3「3s 上次使用物品 → 自动切换/补货」选择最相似槽位。
 *
 * <pre>
 * getSimilarityToItem(item): item==this || item.cv==this.cv → 100；
 *    item.getClass()==this.getClass() && similarToItemsOfSameClass() → 99；
 *    else 遍历 this.getSimilarClasses()，命中第 i 项 → 100-(i+2)；否则 0。
 * </pre>
 *
 * <p>各类 {@code getSimilarClasses}（顺序即索引，决定相似度值）：
 * <ul>
 *   <li>{@code xj}（全部工具/武器）{@code similarToItemsOfSameClass()=true}；{@code wp}(弓) 同。</li>
 *   <li>铲 {@code ItemShovel} → [mattock, hoe]；锄 {@code yb} → [mattock, shovel]；鹤嘴锄 {@code ItemMattock} → [hoe, shovel]；</li>
 *   <li>斧 {@code ya} → [battleaxe, hatchet] + weapon_classes；短柄斧 {@code ItemHatchet} → [axe, battleaxe]；</li>
 *   <li>镐 {@code yn} → [warhammer] + weapon_classes；战锤 {@code ItemWarHammer} → [pickaxe] + weapon_classes；</li>
 *   <li>剑 {@code zl} → weapon_classes；战斧 {@code ItemBattleAxe} → weapon_classes + [axe, hatchet]；</li>
 *   <li>镰刀 {@code ItemScythe} → [sword, dagger, knife]。</li>
 *   <li>{@code xj.weapon_classes} = [sword, battleaxe, warhammer, dagger, club, pickaxe, cudgel, knife]（顺序）。</li>
 * </ul>
 *
 * <p><b>登记（近似/未做）</b>：① 端口以**工具类型字符串**（{@link MiteToolStats#of}）替代 R196 的类层级；
 * ② {@code ud:72} 的「砂砾 + 铲 → 1」特例与 {@code ud:74} 的「{@code item.n() && 子类型不同 → 0}」未建模；
 * ③ 方块物品（{@code zh}）、桶（{@code wr}）、碗（{@code ItemBowl}）、弓强化材质等类级覆写未逐项映射（非工具 → 0）。
 */
public final class MiteItemSimilarity {
	private MiteItemSimilarity() {
	}

	/** R196 {@code xj.weapon_classes}（顺序即索引）。 */
	private static final List<String> WEAPON_CLASSES = List.of(
			"sword", "battleaxe", "warhammer", "dagger", "club", "pickaxe", "cudgel", "knife");

	/** R196 {@code xj}/{@code wp} 的 {@code similarToItemsOfSameClass()=true}。 */
	private static boolean similarToItemsOfSameClass(String type) {
		return type != null && !"bow".equals(type) ? isToolType(type) : "bow".equals(type);
	}

	private static boolean isToolType(String type) {
		return WEAPON_CLASSES.contains(type) || List.of("shovel", "hoe", "axe", "hatchet", "mattock", "scythe")
				.contains(type);
	}

	/** R196 各 {@code getSimilarClasses()}（有序）。 */
	private static List<String> similarClasses(String type) {
		return switch (type) {
			case "shovel" -> List.of("mattock", "hoe");
			case "hoe" -> List.of("mattock", "shovel");
			case "mattock" -> List.of("hoe", "shovel");
			case "axe" -> splice(List.of("battleaxe", "hatchet"), WEAPON_CLASSES);
			case "hatchet" -> List.of("axe", "battleaxe");
			case "pickaxe" -> splice(List.of("warhammer"), WEAPON_CLASSES);
			case "warhammer" -> splice(List.of("pickaxe"), WEAPON_CLASSES);
			case "sword" -> WEAPON_CLASSES;
			case "battleaxe" -> splice(WEAPON_CLASSES, List.of("axe", "hatchet"));
			case "scythe" -> List.of("sword", "dagger", "knife");
			default -> List.of();
		};
	}

	private static List<String> splice(List<String> first, List<String> second) {
		java.util.ArrayList<String> spliced = new java.util.ArrayList<>(first.size() + second.size());
		spliced.addAll(first);
		spliced.addAll(second);
		return spliced;
	}

	/** 端口物品 → R196 工具/武器类（{@code xj}/{@code wp}）。 */
	private static String typeOf(ItemStack stack) {
		MiteToolStats.Tool tool = MiteToolStats.of(stack);
		if (tool != null) {
			return tool.type();
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (id != null && ("bow".equals(id.getPath()) || id.getPath().endsWith("_bow"))) {
			return "bow";
		}

		return null;
	}

	/** R196 {@code previous.getSimilarityToItem(candidate)}（{@code ud:77}）。 */
	public static int similarity(ItemStack previous, ItemStack candidate) {
		if (previous.isEmpty() || candidate.isEmpty()) {
			return 0;
		}

		Identifier previousId = BuiltInRegistries.ITEM.getKey(previous.getItem());
		Identifier candidateId = BuiltInRegistries.ITEM.getKey(candidate.getItem());

		if (previousId == null || candidateId == null) {
			return 0;
		}

		if (previousId.equals(candidateId)) {
			return 100; // yc:1060 item.cv == this.cv
		}

		String previousType = typeOf(previous);
		String candidateType = typeOf(candidate);
		// yc:1068-1077: an unrelated item class never matches a tool substitute.
		// Ordinary items have no mapped tool class; List.of(...).indexOf(null) throws.
		if (previousType == null || candidateType == null) {
			return 0;
		}

		if (previousType.equals(candidateType) && similarToItemsOfSameClass(previousType)) {
			return 99; // yc:1064
		}

		int index = similarClasses(previousType).indexOf(candidateType);
		if (index >= 0) {
			return 100 - (index + 2); // yc:1070-1073
		}

		return 0;
	}
}
