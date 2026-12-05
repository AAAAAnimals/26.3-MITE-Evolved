package com.mite.food;

import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * MITE 食物数值表。出处：反编译 {@code yc.java} 的 {@code setFoodValue(...)} /
 * {@code ItemFood}/{@code ItemMeat}/{@code ItemBowl} 构造参数。
 *
 * <p>{@code satiation} 与 {@code nutrition} 为 MITE 原始值；{@code sugar} 为含糖量
 * （胰岛素响应 = sugar*4.8，见 yc.java:1240）；三类营养按 MITE 规则提供
 * {@code nutrition*8000}（yc.java:1647）。
 *
	 * <p>表内每个条目均须对应R196 {@code yc.java}/{@code ItemMeat.java}/{@code ItemBowl.java}
	 * 的明确构造参数；未找到原码条目的食物不在此表中臆测注册。
 */
public final class MiteFoodValues {
	public record Value(int satiation, int nutrition, int sugar, boolean protein, boolean essentialFats,
			boolean phytonutrients, boolean alwaysEdible) {
	}

	private static final Map<Identifier, Value> VALUES = new HashMap<>();

	private MiteFoodValues() {
	}

	public static Value get(Identifier itemId) {
		return VALUES.get(itemId);
	}

	/** 只读视图（工单 #35 参考数据导出：{@code food_value.txt}）。 */
	public static Map<Identifier, Value> values() {
		return java.util.Collections.unmodifiableMap(VALUES);
	}

	private static void put(String id, int satiation, int nutrition, int sugar, boolean protein, boolean fats,
			boolean phyto, boolean alwaysEdible) {
		VALUES.put(Identifier.parse(id),
				new Value(satiation, nutrition, sugar, protein, fats, phyto, alwaysEdible));
	}

	private static void put(String id, int satiation, int nutrition, int sugar, boolean protein, boolean fats,
			boolean phyto) {
		put(id, satiation, nutrition, sugar, protein, fats, phyto, false);
	}

	private static void put(String id, int satiation, int nutrition, boolean protein, boolean fats, boolean phyto) {
		put(id, satiation, nutrition, 0, protein, fats, phyto);
	}

	/** 供 MITE 自定义食物注册时写入数值。 */
	public static void register(String id, int satiation, int nutrition, int sugar, boolean protein, boolean fats,
			boolean phyto) {
		put(id, satiation, nutrition, sugar, protein, fats, phyto);
	}

	/**
	 * {@code yc.java:1256-1262 setAlwaysEdible}：无视饱食/营养上限（{@code uf.java:1907-1908}）。
	 * R196 中仅 {@code bowlMilk}（{@code yc.java:392-397}）使用。
	 */
	public static void registerAlwaysEdible(String id, int satiation, int nutrition, int sugar, boolean protein,
			boolean fats, boolean phyto) {
		put(id, satiation, nutrition, sugar, protein, fats, phyto, true);
	}

	static {
		put("minecraft:milk_bucket", 0, 4, 0, true, false, false, true); // yi:3-7
		// R196 xm:3（extends xx，ItemFood）：satiation 1 / nutrition 3 / protein true /
		// essential_fats = MITEConstant.egg_has_essential_fats（:47 = false）/ phyto false。
		put("minecraft:egg", 1, 3, 0, true, false, false);
		// 水果/植物
		put("minecraft:apple", 2, 1, 1000, false, false, true);
		put("minecraft:melon_slice", 1, 1, 1000, false, false, true);
		// O-022（2026-10-16）：`sweet_berries`/`glow_berries` 属 **R196 不存在的现代物品**（原注释即已自认），
		// 且已在 `mite/remove_items.txt:1085/452` 注销 ⇒ **删除注册**：红线 1 下 R196 没有的东西不给食物值。
		// （不变量由守卫 `R196NoRemovedVanillaRefCheck` 的基线棘轮强制。）
		// 谷物/加工
		put("minecraft:bread", 8, 2, false, false, false);
		put("minecraft:cookie", 3, 1, 250, false, false, false);
		put("minecraft:pumpkin_pie", 10, 6, 1000, true, false, true);
		put("minecraft:sugar", 1, 0, 1000, false, false, false);
		put("minecraft:wheat_seeds", 1, 0, false, true, false);
		put("minecraft:pumpkin_seeds", 1, 2, false, true, false);
		put("minecraft:melon_seeds", 1, 1, false, true, false);
		put("minecraft:nether_wart", 1, 1, false, false, false);
		// yc:140 bM = new yv(135, 1, 2, false, true, ...)；yv 构造第 4/5 参为 (has_protein, has_phytonutrients)，
		// 且 yv 硬编码 essential_fats=false（yv.java:5-8）⇒ 胡萝卜 = **植物营养素**（非必需脂肪）。
		put("minecraft:carrot", 1, 2, false, false, true);
		// yc:152 bR（金萝卜）= xx(140, vegetable, 1, 2, false, false, true, ...) 同为植物营养素。
		put("minecraft:golden_carrot", 1, 2, false, false, true);
		put("minecraft:potato", 3, 1, false, false, false);
		put("minecraft:baked_potato", 6, 2, false, false, false);
		put("minecraft:poisonous_potato", 2, 0, false, false, false);
		// xy构造糖1000/植物营养；yc.av.k()无视饱食限制。
		put("minecraft:golden_apple", 2, 1, 1000, false, false, true, true);
		put("minecraft:enchanted_golden_apple", 2, 1, 1000, false, false, true, true);
		// 肉
		// ItemMeat构造固定protein=true；is_cooked不是has_essential_fats。
		put("minecraft:porkchop", 4, 4, true, false, false);
		put("minecraft:cooked_porkchop", 8, 8, true, false, false);
		put("minecraft:beef", 5, 5, true, false, false);
		put("minecraft:cooked_beef", 10, 10, true, false, false);
		put("minecraft:chicken", 3, 3, true, false, false);
		put("minecraft:cooked_chicken", 6, 6, true, false, false);
		put("minecraft:mutton", 3, 3, true, false, false);
		put("minecraft:cooked_mutton", 6, 6, true, false, false);
		put("minecraft:rotten_flesh", 2, 1, true, false, false);
		put("minecraft:spider_eye", 0, 1, true, false, false);
		// 鱼
		put("minecraft:cod", 3, 3, true, true, false);
		put("minecraft:cooked_cod", 6, 6, true, true, false);
		// O-022（2026-10-16）：`salmon`/`cooked_salmon` 已在 `mite/remove_items.txt:956/235` 注销（R196 无此物）
		// ⇒ 删除死条目；其它子系统（MiteComposting / MiteFurnaceSizzle / MiteSmelting / MiteAchievementGrant）
		// 中的同 id 引用**不在本单范围**，已登记（报告 §1）。
		// 汤
		// GD-8（2026-10-16）：`minecraft:mushroom_stew` 原版同名物已移除 ⇒ 该行删除（自有件见下方 `mite:bowl_mushroom_stew`）。
		// yc.g[ak.cF]/[al.cF]（zh 物品方块按 g[256+(id-256)] 注册 → 即蘑菇物品）：
		// setFoodValue(1,1,false,false,false)；红蘑菇另在 zh:106-111 附加中毒200/反胃1200lv4。
		put("minecraft:brown_mushroom", 1, 1, false, false, false);
		put("minecraft:red_mushroom", 1, 1, false, false, false);
		// O-022 去重（2026-10-16）：`mite:bowl_mushroom_stew` 的**单一真源 = `MiteFoods.java:55`**
		// `register("bowl_mushroom_stew", 2, 4, 0, false, false, false)` —— 该处在**注册物品的同时**调用
		// `MiteFoodValues.register("mite:" + name, …)`（`MiteFoods.java:32-35`）⇒ 值随物品登记走，本表不再重复 put。
	}
}
