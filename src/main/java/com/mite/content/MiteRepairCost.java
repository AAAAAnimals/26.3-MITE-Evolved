package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * R196 物品修复费用（{@code yc.getRepairCost()}）：用于铁砧**消耗品修理**的单次修理量
 * （{@code va.e:160} {@code repair_amount = min(maxDamage, maxDamage / ye.C())}，{@code ye.C()=item.getRepairCost()}）。
 *
 * <ul>
 *   <li>工具 {@code xj.getRepairCost():286-288} = {@code getNumComponentsForDurability() × 2}；</li>
 *   <li>盔甲 {@code wh.getRepairCost():338-340} = {@code 部件数 × 2 / (皮革||锁链 ? 2 : 1)}；</li>
 *   <li>基类 {@code yc.getRepairCost():990-992} = 0。</li>
 * </ul>
 *
 * <p>端口部件数复用 {@link MiteTools#components}/{@link MiteArmor#components}（同源 canonical）。
 * 非 MITE 物品返回 0（= 基类）。
 *
 * <p><b>2026-10-13（07–12 收缩窗口）</b>：R196 对**原版 id** 的护甲/工具（皮革/锁链/铁/金）同样适用本式——
 * 故本方法现同时覆盖 {@code minecraft:} 命名空间的铁/金/木工具（{@link MiteToolStats#of} 已映射）与
 * 皮革/锁链/铁/金护甲（{@code wh} 的 {@code getRepairCost(false)} 除 2 规则：皮革/锁链 ÷2、铁/金 ÷1）。
 */
public final class MiteRepairCost {
	private MiteRepairCost() {
	}

	public static int repairCost(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return 0;
		}

		String path = id.getPath();
		if ("mite".equals(id.getNamespace()) && (path.equals("mithril_bow") || path.equals("ancient_metal_bow"))) return 2;
		if (stack.getItem() instanceof net.minecraft.world.item.FishingRodItem) return 1; // xv:133; repair item remains null.

		// R196 用原版 id 保留的铁/金/木工具（xj）——MiteToolStats.of 对 minecraft: 命名空间亦映射。
		MiteToolStats.Tool tool = MiteToolStats.of(stack);

		if (tool != null) {
			return MiteTools.components(tool.type()) * 2;
		}

		boolean reduced = false;
		String base = path;

		if ("mite".equals(id.getNamespace())) {
			if (path.endsWith("_chain")) {
				// 锁链（is_chain_mail）：wh.getRepairCost() 无参 = getRepairCost(is_chain_mail=true) → ÷2。
				reduced = true;
				base = path.substring(0, path.length() - "_chain".length());
			}
		} else if ("minecraft".equals(id.getNamespace())) {
			// R196 原版护甲项（wh）：皮革 getRepairCost(false)=components*2/2；锁链专用式 maxDamage*2/getRepairCost(false)
			// 与 getRepairCost(false)=components*2 相消 → 净除数 = components；铁/金 getRepairCost(false)=components*2。
			reduced = path.startsWith("leather_") || path.startsWith("chainmail_");
		} else {
			return 0;
		}

		String type = armorType(base);

		if (type == null) {
			return 0;
		}

		return MiteArmor.components(type) * 2 / (reduced ? 2 : 1);
	}

	/** {@code _helmet}/{@code _chestplate}/{@code _leggings}/{@code _boots} → canonical 部件类型名。 */
	private static String armorType(String path) {
		if (path.endsWith("_helmet")) {
			return "helmet";
		}

		if (path.endsWith("_chestplate")) {
			return "chestplate";
		}

		if (path.endsWith("_leggings")) {
			return "leggings";
		}

		if (path.endsWith("_boots")) {
			return "boots";
		}

		return null;
	}
}
