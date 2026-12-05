package com.mite.content;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * R196 修复材质（{@code yc.getMaterialForRepairs()} → {@code akc}）——用于铁砧**金属耐久门**
 * （{@code va.isRepairing:71-75/84-89}）：修复材质为金属且耐久 &gt; 铁砧金属耐久时修理失败。
 *
 * <p>金属材质耐久（{@code EnumEquipmentMaterial.durability}，仅 {@code akc.setMetal(true)} 者）：
 * 铜/银/锈铁/金 4、铁 8、古金属 16、秘银 64、艾德曼 256。
 * {@code akc.setMetal(false):302-305} 的false仅控制酸蚀，金仍是金属。
 *
 * <p>实际minecraft铁/金载体与mite物品按同一材质映射；非金属 → 0。
 */
public final class MiteRepairMaterial {
	private MiteRepairMaterial() {
	}

	/** R196 金属材质耐久（{@code akc.<metal>.durability}，{@code EnumEquipmentMaterial}）。 */
	private static final Map<String, Integer> METAL_DURABILITY = new LinkedHashMap<>(Map.of(
			"gold", 4,
			"rusted_iron", 4,
			"copper", 4,
			"silver", 4,
			"iron", 8,
			"ancient_metal", 16,
			"mithril", 64,
			"adamantium", 256));

	/**
	 * canonical UNKNOWN：端口里查不到材质清单的 id。**不进任何材质集合**（既不算金属、也不参与修复），
	 * 首次记录时打印一次，供数据 owner 补 {@code r196_item_materials.tsv} / {@code port_to_r196_ids.tsv} 行。
	 */
	private static final java.util.Set<String> UNKNOWN =
			java.util.Collections.synchronizedSet(new java.util.LinkedHashSet<>());

	/** va:70/83 uses the material of the actual repairing branch input. */
	public static int metalDurability(ItemStack stack) {
		return stack.isEmpty() ? 0 : METAL_DURABILITY.getOrDefault(material(BuiltInRegistries.ITEM.getKey(stack.getItem())), 0);
	}

	/**
	 * canonical {@code getMaterialForDurability():963-965} → {@code getExclusiveMaterial():1514-1524}
	 * ，以及工具/钓竿等的类覆写；**判据是物品的 canonical 材质清单，不是物品名字符串**。
	 *
	 * <p><b>四条分岔</b>（原先用名字模式推导，正是 11 条别名不对称的根因）：
	 * <ol>
	 *   <li>清单只有一项 → 就是 {@code getExclusiveMaterial()}；</li>
	 *   <li>多项且含金属 → 取金属项（工具 {@code xj:14-19} 把 wood 追加到末位，刀头材质在首位；
	 *       钓竿 {@code xv:114-125} 覆写返回钩材质）；</li>
	 *   <li>多项且无金属 → 取首项（同上，首项即头部材质；canonical 的 {@code getRepairItem()} 对非金属一律 null）；</li>
	 *   <li>查不到清单 → 记为 UNKNOWN，**不进入任何材质集合**，构建/首次访问时打印一次以便补数据行。</li>
	 * </ol>
	 */
	public static String material(Identifier id) {
		if (id == null) {
			return "";
		}

		java.util.List<String> materials = MiteItemDissolve.portMaterials(id);

		if (materials.isEmpty()) {
			if (UNKNOWN.add(id.toString())) {
				com.mite.MiteMod.LOGGER.debug("[MITE] repair material UNKNOWN (no canonical material row): {}", id);
			}

			return "";
		}

		if (materials.size() == 1) {
			return materials.get(0);
		}

		// 多材质：canonical 由 getMaterialForDurability() 覆写决定（yc:963-965）；xj:14-19 把 wood 追加在末位。
		for (String candidate : materials) {
			if (METAL_DURABILITY.containsKey(candidate)) {
				return candidate;
			}
		}

		return materials.get(0);
	}

	/** Bind-time policy for live R196 damageable carriers; rods' exclusive material is null (yc:1514-1520). */
	public static boolean hasRepairPolicy(Identifier id) {
		if (id == null || !(id.getNamespace().equals("minecraft") || id.getNamespace().equals("mite"))) return false;
		String path = id.getPath();
		if (path.endsWith("fishing_rod") || path.endsWith("carrot_on_a_stick") || path.equals("flint_and_steel")) return true;
		if (path.endsWith("_chain")) path = path.substring(0, path.length() - 6);
		return path.endsWith("_helmet") || path.endsWith("_chestplate") || path.endsWith("_leggings") || path.endsWith("_boots")
				|| path.endsWith("_pickaxe") || path.endsWith("_shovel") || path.endsWith("_axe") || path.endsWith("_hoe")
				|| path.endsWith("_sword") || path.endsWith("_dagger") || path.endsWith("_knife") || path.endsWith("_hatchet")
				|| path.endsWith("_mattock") || path.endsWith("_warhammer") || path.endsWith("_battleaxe") || path.endsWith("_scythe")
				|| path.endsWith("_club") || path.endsWith("_cudgel") || path.equals("shears") || path.endsWith("_shears")
				|| path.equals("bow") || path.equals("mithril_bow") || path.equals("ancient_metal_bow");
	}

	/**
	 * canonical {@code yc.getRepairItem():971-987}：由**修复材质**换成对应金属粒（耐久修复消耗品）。
	 *
	 * <p>逐项：copper→{@code copperNugget}、silver→{@code silverNugget}、gold→{@code bs}（金粒）、
	 * iron/rusted_iron→{@code ironNugget}、mithril→{@code mithrilNugget}、adamantium→{@code adamantiumNugget}、
	 * ancient_metal→{@code ancientMetalNugget}，其余材质（含 null）→ null（该物品**不可**用材料修复）。
	 *
	 * <p>返回的 id 供 {@code R196ItemComponentsMixin} 写入 REPAIRABLE 组件；canonical 的
	 * {@code getIsRepairable:148-149} 是「物品身份相等」比较，因此这里必须给**具体物品**而不是标签。
	 */
	public static Identifier repairItem(Identifier id) {
		if (id == null) {
			return null;
		}

		if (id.getPath().equals("flint_and_steel")) {
			return null; // xw:17 repair cost0; no consumable repair.
		}

		String material = material(id);

		if (material.equals("iron") || material.equals("rusted_iron")) {
			return Identifier.withDefaultNamespace("iron_nugget");
		}

		if (material.equals("gold")) {
			return Identifier.withDefaultNamespace("gold_nugget");
		}

		if (METAL_DURABILITY.containsKey(material)) {
			return Identifier.fromNamespaceAndPath("mite", material + "_nugget");
		}

		return null;
	}
}
