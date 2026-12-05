package com.mite.content;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantable;

/**
 * R196 **vanilla 承载物**的附魔能力（canonical {@code EnumEquipmentMaterial.enchantability} ↔ {@code yc} 注册行）。
 *
 * <p><b>为什么必须单独做</b>：R196 里「铁/金的镐·锹·斧·锄·剑」与「皮革/锁链/铁/金护甲」等**就是原版物品 id**
 * （`yc.h/i/j/s/R`＝原版 iron 工具、`yc.J/K/L/I/T`＝原版 golden 工具、`yc.X/Y/Z/aa`＝leather、`yc.af/ag/ah/ai`＝iron、
 * `yc.an/ao/ap/aq`＝golden、`yc.helmetChainIron/plateChainIron/legsChainIron/bootsChainIron`＝**chainmail（材质 = `akc.f` iron）**、
 * `yc.bg`＝shears、`xv fishingRodIron`(90)、`ws carrotOnAStickIron`(142)、`yc.u`＝wooden_shovel）；
 * 而 {@link MiteTools}/{@link MiteArmor} 只给 **`mite:` 物品**设 `DataComponents.ENCHANTABLE`
 * ⇒ 这些 vanilla 承载物会**保留现代值**（iron 14 / gold 22 / wood 15 / leather 15 / chainmail 12 / bow 1 / fishing_rod 1/…）
 * 与 R196 不符。
 *
 * <p><b>落地方式</b>：vanilla 物品的组件不能靠 {@code Item.Properties} 改（注册期已构建）⇒ 由
 * {@code mixin/DataComponentInitializersMixin} 在**数据包式组件补丁 map**里为这些 id 补
 * {@code DataComponents.ENCHANTABLE}（26.3 `DataComponentInitializers:56/70-77`：该 map 逐条被
 * {@code addBuilder} → {@code createInitializerForRegistry} 建 {@code BakedEntry(element, builder.build())} ⇒
 * `Holder.Reference.components()` 是**叠加补丁层**，只设 ENCHANTABLE 不会抹掉原版其它组件）。
 *
 * <p><b>承载清单的单一事实源</b>：{@link MiteContentRemoval#PORT_REQUIRED_ITEMS}（R196 要求保留的 vanilla 物品）
 * ∪ 4 个显式项（`shears`/`bow`/`fishing_rod`/`carrot_on_a_stick`，该清单未列但 R196 确以 vanilla 承载）。
 * 木工具族**只有** `wooden_shovel`（R196 `yc.u`；勿按现代族名扩表——红线 1）。**值 0 的材质不设组件**（R196 0 = 不可附魔）。
 *
 * <p><b>未游戏验证</b>：仅离线守卫 + 构建验证；游戏内数值验收另登（见 `docs`/待测清单）。
 */
public final class MiteVanillaEnchantability {
	private MiteVanillaEnchantability() {
	}

	// canonical EnumEquipmentMaterial.enchantability（enum 声明顺序取值）
	public static final int LEATHER = 10;
	public static final int WOOD = 10;
	public static final int GOLD = 50;
	public static final int IRON = 30;
	public static final int ANCIENT_METAL = 40;
	public static final int MITHRIL = 100;
	public static final int ADAMANTIUM = 40;
	public static final int DIAMOND = 100;
	/**
	 * canonical {@code EnumEquipmentMaterial.quartz(4.0F, 40)} / {@code emerald(8.0F, 70)}
	 * （canonical enum 第 16/17 行；此前端口未登记 ⇒ 审计 EMAT-15/16）。
	 *
	 * <p><b>为什么只登记常数、<u>不</u>进 {@link #CARRIERS}</b>（O-017 项 1 的取证结论）：R196 里
	 * quartz/emerald **没有任何装备**用它 —— 全量检索 {@code akc.quartz}/{@code akc.emerald} 只命中
	 * {@code ItemRock}（宝石：{@code yc.java:137} emerald、{@code yc.java:171} quartz）、
	 * {@code ItemShard}（碎片：{@code yc.java:349/351}）、方块（{@code aqz.java:168/172/192} 矿石/方块/
	 * 绿宝石附魔台）与合成难度表（{@code aph.java:14}、{@code apz.java:94}）。
	 * 而附魔能力只由**装备类**读到：基础 {@code yc.c()} 恒返回 0（{@code yc.java:928}），
	 * 仅 {@code xj}（工具 {@code xj.java:236}）/ {@code xv}（钓竿 {@code xv.java:110}）/
	 * {@code wh}、{@code wp}（护甲 {@code wh.java:102}）覆写 {@code c()} 去读
	 * {@code getMaterialForEnchantment().enchantability}；且 {@code xj} 的
	 * {@code getMaterialForEnchantment()} 直接返回**工具材质**（{@code xj.java:255-257}），
	 * 而没有任何工具/护甲以 quartz/emerald 构造。
	 * ⇒ 这两个值在 R196 中**不可达**：把原版 {@code minecraft:emerald}/{@code minecraft:quartz}
	 * 列进 CARRIERS 反而**引入**偏离（宝石是 {@code ItemRock} ⇒ {@code c()=0} = 不可附魔）。
	 * 故此处只登记 canonical 数值（数据完整性 / 17 项对齐），并由
	 * {@code tools/validation/R196VanillaEnchantabilityCheck} **负向断言**它们不得成为承载物。
	 */
	public static final int QUARTZ = 40;
	public static final int EMERALD = 70;

	/** vanilla 承载物注册名 → R196 附魔能力（逐条取证见类注释；顺序稳定便于守卫/报告阅读）。 */
	public static final Map<String, Integer> CARRIERS = carriers();

	private static Map<String, Integer> carriers() {
		Map<String, Integer> map = new LinkedHashMap<>();

		// `yc:13-15/23/38`（akc.f iron）：iron 工具五件
		map.put("minecraft:iron_shovel", IRON);
		map.put("minecraft:iron_pickaxe", IRON);
		map.put("minecraft:iron_axe", IRON);
		map.put("minecraft:iron_sword", IRON);
		map.put("minecraft:iron_hoe", IRON);
		// `yc:50-53`（akc.f）iron 护甲四件
		map.put("minecraft:iron_helmet", IRON);
		map.put("minecraft:iron_chestplate", IRON);
		map.put("minecraft:iron_leggings", IRON);
		map.put("minecraft:iron_boots", IRON);
		// `yc:46-49`（`new ItemHelmet(46, akc.f, true)` 等，is_chain_mail=true）⇒ 材质仍是 akc.f iron ⇒ **30（不是 ancient_metal 40）**
		map.put("minecraft:chainmail_helmet", IRON);
		map.put("minecraft:chainmail_chestplate", IRON);
		map.put("minecraft:chainmail_leggings", IRON);
		map.put("minecraft:chainmail_boots", IRON);
		// `yc:100 bg`(akc.f)、`yc:90 fishingRodIron`(akc.f)（`xv` 覆写 `c()` ⇒ 钩材质 iron 30）。
		// `yc:158 carrotOnAStickIron` 同为 akc.f，但 `ws` **未覆写** `c()`/`getMaterialForEnchantment()`
		// ⇒ 沿用 `yc.c()` = 0（aaw:224/267 以 `item.c()` 为附魔能力）⇒ 胡萝卜钓竿**不可附魔**（b11.6 canonical 更正）。
		map.put("minecraft:shears", IRON);
		// GD-8（2026-10-16）：`minecraft:fishing_rod`（R196 `yc:87 fishingRodIron = xv(90, akc.f)`）与
		// `minecraft:wooden_shovel`（R196 `yc:24 u = ItemShovel(13, akc.d)`）的**原版同名物已移除** ⇒
		// 其附魔能力由**自有件**承载：`mite:iron_fishing_rod`（表值 30，见 `MiteTools.FISHING_ROD_ENCHANTABILITY`）
		// 与 `mite:wood_shovel`（`MiteStartingTools:62/74` enchant=10）⇒ 本表不再列这两个原版 id。

		// `yc:27-30/38`（akc.gold）golden 工具五件 + `yc:55-58` golden 护甲四件
		map.put("minecraft:golden_shovel", GOLD);
		map.put("minecraft:golden_pickaxe", GOLD);
		map.put("minecraft:golden_axe", GOLD);
		map.put("minecraft:golden_sword", GOLD);
		map.put("minecraft:golden_hoe", GOLD);
		map.put("minecraft:golden_helmet", GOLD);
		map.put("minecraft:golden_chestplate", GOLD);
		map.put("minecraft:golden_leggings", GOLD);
		map.put("minecraft:golden_boots", GOLD);

		// `yc:43-46`（akc.leather）皮革护甲四件；`yc:24 u`（akc.d wood）wooden_shovel
		map.put("minecraft:leather_helmet", LEATHER);
		map.put("minecraft:leather_chestplate", LEATHER);
		map.put("minecraft:leather_leggings", LEATHER);
		map.put("minecraft:leather_boots", LEATHER);
		// GD-8（2026-10-16）：`minecraft:wooden_shovel` 原版同名物已移除 ⇒ 木锹 10 由自有件 `mite:wood_shovel`
		// 承载（`MiteStartingTools:62/74` enchant=10）；本表不再列该原版 id。

		map.put("minecraft:book", 30); // wn.c():12-13.

		// bow：R196 `yc` 的弓族为 vanilla 承载（材质 wood）⇒ 10
		map.put("minecraft:bow", WOOD);

		return Map.copyOf(map);
	}

	/**
	 * 把上表的 ENCHANTABLE 叠加进数据组件初始化 map（由 {@code DataComponentInitializersMixin} 在
	 * 剔除缺失元素**之前**调用）。
	 *
	 * <p><b>为什么用 {@code get} 而不是新建 Builder（2026-10-15 实核修正）</b>：26.3 的
	 * {@code Item.<init>:150-153} 对**每一个**物品都执行
	 * {@code BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.add(itemId, componentInitializer)} ⇒
	 * 每个已注册物品在 {@code runInitializers} 返回的 map 里**都已有自己的 Builder**（含
	 * {@code COMMON_ITEM_COMPONENTS} 与全部属性/名称/模型组件）。因此本表只需在这些既有 Builder 上
	 * {@code set(ENCHANTABLE)}（**叠加**，不动其它组件 —— 也正因如此，绑定后 {@code bindComponents}
	 * 的语义 = 用「原组件 + ENCHANTABLE」整体替换，不会丢组件）。
	 *
	 * <p>且 {@code DataComponentMap.builder()} 为**包私有**（{@code DataComponentMap.java:80}）⇒
	 * 本包无法新建 Builder；此路径**也无需**新建。取不到 Builder（理论上仅当该物品未注册）即跳过。
	 */
	public static void bind(Map<ResourceKey<?>, DataComponentMap.Builder> builders) {
		for (Map.Entry<String, Integer> entry : CARRIERS.entrySet()) {
			int value = entry.getValue();

			if (value <= 0) {
				continue;
			}

			ResourceKey<Item> key;

			try {
				key = ResourceKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.parse(entry.getKey()));
			} catch (RuntimeException e) {
				continue;
			}

			DataComponentMap.Builder builder = builders.get(key);

			if (builder == null) {
				continue;
			}

			builder.set(DataComponents.ENCHANTABLE, new Enchantable(value));
		}
	}
}
