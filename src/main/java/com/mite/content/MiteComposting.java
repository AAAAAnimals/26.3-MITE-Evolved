package com.mite.content;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * R196「箱子蠕虫堆肥」的物品堆肥值 / 残余物 / 额外产出表。
 *
 * <p><b>权威来源</b>：R196 运行时生成的 {@code MITE/reference/item_composting.txt}
 * （由 {@code ReferenceFileWriter:592-628} 逐物品导出 {@code getCompostingValue()}/{@code getCompostingRemains()}）。
 * 该表即 R196 实际堆肥值，故此处**直接照表登记**，而不是用 {@code yc.getCompostingValue():1766-1774} 的
 * {@code (getSatiation(null)+getNutrition())*0.1F} 反推（后者对种子/蘑菇/方块物品等被
 * {@code ItemMeat}/{@code ItemBowl}/{@code zh}/特殊覆写改写，反推会错）。
 *
 * <p>canonical 覆写点：{@code yc.getCompostingValue:1766-1774}（基类：面粉 0.8 / 小麦 0.5 / 纸 0.1，
 * 其余 {@code (satiation+nutrition)*0.1}）、{@code yc.getCompostingRemains:1776-1778}（默认 null）、
 * {@code ItemMeat.getCompostingValue:15-24}（熟肉取**生肉**前一 id 的值；生/熟虫 0/0.1）、
 * {@code ItemBowl.getCompostingValue:194-197}/{@code getCompostingRemains:199-202}（碗 → 空容器）、
 * {@code zh.getCompostingValue:250-266}/{@code getCompostingRemains:268-272}（方块物品：南瓜/南瓜灯 → 南瓜种子，
 * 西瓜 → 西瓜种子，干草块 4.5，蛋糕 2.4 …）。
 *
 * <p>{@link #EXTRA_TORCH}：南瓜灯额外产 1 火把（{@code ary.checkForWormComposting:320,344-352}，
 * {@code aqz.bk} 判定 + {@code yc.getItem(aqz.av)}）。
 */
public final class MiteComposting {
	private MiteComposting() {
	}

	/** 堆肥残余物（物品 + 数量）。 */
	public record Remains(Item item, int count) {
	}

	private static final Map<Item, Float> VALUES = new HashMap<>();
	private static final Map<Item, Remains> REMAINS = new HashMap<>();
	private static final Set<Item> EXTRA_TORCH = new HashSet<>();

	private static Optional<Item> item(String id) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id));
	}

	private static void put(String id, float value) {
		item(id).ifPresent(i -> VALUES.put(i, value));
	}

	private static void putRemains(String id, String remainsId, int count) {
		item(id).ifPresent(i -> item(remainsId).ifPresent(r -> REMAINS.put(i, new Remains(r, count))));
	}

	private static void putExtraTorch(String id) {
		item(id).ifPresent(EXTRA_TORCH::add);
	}

	/** 该物品堆的堆肥值；不可堆肥则为 0。对应 {@code yc.getCompostingValue()} 的消费点。 */
	public static float value(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0.0F;
		}
		return VALUES.getOrDefault(stack.getItem(), 0.0F);
	}

	/** {@code ye.canBeCompostedByWorms:1308-1309} = {@code getCompostingValue() > 0}。 */
	public static boolean canBeComposted(ItemStack stack) {
		return !stack.isEmpty() && value(stack) > 0.0F;
	}

	/** 堆肥残余物；无则为 null（{@code yc.getCompostingRemains:1776-1778}）。 */
	public static Remains remains(ItemStack stack) {
		return REMAINS.get(stack.getItem());
	}

	/** 是否为「额外产火把」的堆肥源（南瓜灯）。 */
	public static boolean givesExtraTorch(ItemStack stack) {
		return EXTRA_TORCH.contains(stack.getItem());
	}

	/** 工单 #35：参考 dump 用枚举（不可变视图；顺序由调用方按注册名排序）。 */
	public static Map<Item, Float> values() {
		return java.util.Collections.unmodifiableMap(VALUES);
	}

	static {
		// 树叶（R196 aqz：4 种，zh 覆写 1.0）
		put("minecraft:oak_leaves", 1.0F);
		put("minecraft:spruce_leaves", 1.0F);
		put("minecraft:birch_leaves", 1.0F);
		put("minecraft:jungle_leaves", 1.0F);
		// 高草 / 蕨（R196 aqz 高草，31:1/31:2 → 0.5）
		put("minecraft:short_grass", 0.5F);
		put("minecraft:fern", 0.5F);
		// 花（R196 `zh.getCompostingValue:250-265`：`else if (block instanceof ane) return 0.25F;`）——
		// R196 花 = `aqz.ai`（蒲公英，`ane(37)`）+ `aqz.aj`/`BlockFlowerMulti` 子类型 {rose0, orchid1, allium2, tulip5, dahlia7, daisy8}
		// ⇒ 端口忠实载体 = `mite:flower_*`（7 个），**值 0.25F**。
		// （原实现用 **0.3F** + 已移除的 vanilla 花 id ⇒ 数值无 canonical 依据 + 死 id；2026-10-15 A 窗修正。）
		put("mite:flower_dandelion", 0.25F);
		put("mite:flower_rose", 0.25F);
		put("mite:flower_orchid", 0.25F);
		put("mite:flower_allium", 0.25F);
		put("mite:flower_tulip", 0.25F);
		put("mite:flower_dahlia", 0.25F);
		put("mite:flower_daisy", 0.25F);
		// 蘑菇（小，红/棕 → 0.5；R196 zh instanceof apj）
		put("minecraft:brown_mushroom", 0.5F);
		put("minecraft:red_mushroom", 0.5F);
		// 南瓜 / 南瓜灯 / 西瓜（zh 覆写 2.0 + 残余种子；南瓜灯另加火把）
		put("minecraft:pumpkin", 2.0F);
		putRemains("minecraft:pumpkin", "minecraft:pumpkin_seeds", 1);
		put("minecraft:jack_o_lantern", 2.0F);
		putRemains("minecraft:jack_o_lantern", "minecraft:pumpkin_seeds", 1);
		putExtraTorch("minecraft:jack_o_lantern");
		put("minecraft:melon", 2.0F);
		putRemains("minecraft:melon", "minecraft:melon_seeds", 1);
		// 蛋糕 2.4 / 藤蔓 1.0 / 睡莲 0.5 / 干草块 4.5
		put("minecraft:cake", 2.4F);
		put("minecraft:vine", 1.0F);
		put("minecraft:lily_pad", 0.5F);
		put("minecraft:hay_block", 4.5F);
		// 原版食物（R196 值，见 item_composting.txt）
		put("minecraft:apple", 0.3F);
		put("mite:bowl_mushroom_stew", 0.6F);
		putRemains("mite:bowl_mushroom_stew", "mite:bowl", 1);
		put("minecraft:wheat", 0.5F);
		put("minecraft:bread", 1.0F);
		put("minecraft:porkchop", 0.8F);
		put("minecraft:cooked_porkchop", 0.8F);
		put("minecraft:paper", 0.1F);
		put("minecraft:cod", 0.6F);
		put("minecraft:cooked_cod", 0.6F);
		// O-025（2026-10-16）：`minecraft:salmon`/`cooked_salmon` 已在 `mite/remove_items.txt:956/235` 注销
		// ⇒ 死条目删除（物品不存在 ⇒ 该堆肥值永不可达）。
		put("minecraft:sugar", 0.1F);
		put("minecraft:cookie", 0.4F);
		put("minecraft:melon_slice", 0.2F);
		put("minecraft:beef", 1.0F);
		put("minecraft:cooked_beef", 1.0F);
		put("minecraft:chicken", 0.6F);
		put("minecraft:cooked_chicken", 0.6F);
		put("minecraft:rotten_flesh", 0.3F);
		put("minecraft:spider_eye", 0.1F);
		put("minecraft:carrot", 0.3F);
		put("minecraft:potato", 0.4F);
		put("minecraft:baked_potato", 0.8F);
		put("minecraft:poisonous_potato", 0.2F);
		put("minecraft:pumpkin_pie", 1.6F);
		put("minecraft:mutton", 0.6F);
		put("minecraft:cooked_mutton", 0.6F);
		// MITE 食品（MiteFoods 注册；R196 id 见 item_composting.txt）
		put("mite:cheese", 0.6F);
		put("mite:flour", 0.8F);
		put("mite:dough", 0.8F);
		put("mite:chocolate", 0.6F);
		put("mite:onion", 0.2F);
		put("mite:orange", 0.3F);
		put("mite:banana", 0.3F);
		put("mite:blueberries", 0.2F);
		// ItemMeat：生虫 0（不可堆肥，不登记）；熟虫 0.1
		put("mite:worm_cooked", 0.1F);
		// 碗装食品：值 + 残余空碗（ItemBowl.getCompostingRemains → 空容器）
		put("mite:bowl_mushroom_stew", 0.6F);
		putRemains("mite:bowl_mushroom_stew", "mite:bowl", 1);
		put("mite:bowl_beef_stew", 3.2F);
		putRemains("mite:bowl_beef_stew", "mite:bowl", 1);
		put("mite:bowl_chicken_soup", 2.0F);
		putRemains("mite:bowl_chicken_soup", "mite:bowl", 1);
		put("mite:bowl_vegetable_soup", 1.2F);
		putRemains("mite:bowl_vegetable_soup", "mite:bowl", 1);
		put("mite:bowl_cream_of_mushroom_soup", 0.8F);
		putRemains("mite:bowl_cream_of_mushroom_soup", "mite:bowl", 1);
		put("mite:bowl_cream_of_vegetable_soup", 1.4F);
		putRemains("mite:bowl_cream_of_vegetable_soup", "mite:bowl", 1);
		put("mite:bowl_pumpkin_soup", 0.3F);
		putRemains("mite:bowl_pumpkin_soup", "mite:bowl", 1);
		put("mite:bowl_mashed_potato", 2.0F);
		putRemains("mite:bowl_mashed_potato", "mite:bowl", 1);
		put("mite:bowl_ice_cream", 0.9F);
		putRemains("mite:bowl_ice_cream", "mite:bowl", 1);
		put("mite:bowl_salad", 0.2F);
		putRemains("mite:bowl_salad", "mite:bowl", 1);
		put("mite:bowl_sorbet", 0.6F);
		putRemains("mite:bowl_sorbet", "mite:bowl", 1);
		put("mite:bowl_porridge", 0.6F);
		putRemains("mite:bowl_porridge", "mite:bowl", 1);
		put("mite:bowl_cereal", 0.6F);
		putRemains("mite:bowl_cereal", "mite:bowl", 1);
		// bowl_milk：ItemBowl 覆写 0.0 → 不登记（不可堆肥）
	}
}
