package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * S1-066：地下世界奖励中缺失的古金属真实身份（canonical {@code yc}）。
 *
 * <p>已注册：`mite:ancient_metal_bow`（R196 `yc:281` `wp`，耐久 `wp:19` ancient_metal=64）、
 * `mite:ancient_metal_fishing_rod`（R196 `yc:436` `xv`，耐久 `xv:11` `(int)(2.0F*material.durability)`=32）、
 * 古金属桶 5 变体 `mite:bucket_ancient_metal{,_water,_lava,_milk,_stone}`（R196 `yc:373/379/385/391/507` `wr`/`yi`/ItemVessel；空桶堆叠 8、满桶 1、不可损伤）。
 *
 * <p>**标记未完成**：熔毁统计 {@code player.a(la.F[...],1)} 与 1500ms 拾取限制、{@code item_consumed_by_lava} 精确效果、
 * {@code kp.soilEnrichment}/{@code kp.makeMycelium} 奖励与 manure FX、{@code isOutdoors} 递归适配、ItemVessel 取奶/家畜补水 {@code 0.25F*4}、石内容；
 * 弓/钓竿的完整行为（附魔能力、修理材料、射击/钓鱼 R196 数值）未逐项核。
 */
public final class MiteAncientMetalItems {
	private MiteAncientMetalItems() {
	}

	public static final Map<String, Item> ITEMS = new LinkedHashMap<>();
	private static final Map<MiteAncientMetalBucket.Content, Item> BUCKETS = new java.util.EnumMap<>(MiteAncientMetalBucket.Content.class);

	private static void register(String name, Item item) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", name));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		ITEMS.put(name, item);
	}

	private static ResourceKey<Item> key(String name) {
		return ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", name));
	}

	/** 桶内容物 → 已注册 Item（同材质 peer 转换用；不返回默认桶）。 */
	public static Item itemFor(MiteAncientMetalBucket.Content content) {
		return BUCKETS.get(content);
	}

	private static void bucket(String name, MiteAncientMetalBucket.Content content, int stacksTo) {
		MiteAncientMetalBucket item = new MiteAncientMetalBucket(
				new Item.Properties().setId(key(name)).stacksTo(stacksTo), content);
		register(name, item);
		BUCKETS.put(content, item);
	}

	public static void register() {
		// 弓：耐久 64（wp:19 ancient_metal）。
		register("ancient_metal_bow", new BowItem(new Item.Properties()
				.setId(key("ancient_metal_bow"))
				.durability(64)
				.enchantable(40)));
		// 钓竿：耐久 (int)(2.0F * 16) = 32（xv:11）；附魔能力真源 = MiteTools.FISHING_ROD_ENCHANTABILITY（古金属 40）。
		register("ancient_metal_fishing_rod", new FishingRodItem(new Item.Properties()
				.setId(key("ancient_metal_fishing_rod"))
				.durability(32)
				.enchantable(MiteTools.FISHING_ROD_ENCHANTABILITY.get("ancient_metal_fishing_rod"))));
		// 古金属桶 5 变体（canonical yc:373/379/385/391/507；空桶堆叠 8、满桶 1、不可损伤）。
		// 同材质 peer 转换由 MiteAncientMetalBucket 处理，不回退 minecraft 默认桶。
		bucket("bucket_ancient_metal", MiteAncientMetalBucket.Content.EMPTY, 8);
		bucket("bucket_ancient_metal_water", MiteAncientMetalBucket.Content.WATER, 1);
		// 岩浆桶：canonical wr.getBurnTime:379-382 = 3200、getHeatLevel = 3。
		// 现代燃料走 DataComponents.COOKING_FUEL（AbstractFurnaceBlockEntity.getBurnDuration 读取）；热度 3 见 MiteFurnaceHeat。
		MiteAncientMetalBucket lava = new MiteAncientMetalBucket(new Item.Properties()
				.setId(key("bucket_ancient_metal_lava")).stacksTo(1)
				.component(net.minecraft.core.component.DataComponents.COOKING_FUEL,
						new net.minecraft.world.item.component.CookingFuel(
								new net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt.Constant(3200),
								new net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat.Constant(1.0F))),
				MiteAncientMetalBucket.Content.LAVA);
		register("bucket_ancient_metal_lava", lava);
		BUCKETS.put(MiteAncientMetalBucket.Content.LAVA, lava);
		// 牛奶（canonical yi:3-18）：真实 FOOD/CONSUMABLE 入口——.food(..., Consumables.MILK_BUCKET)（服务端 ClearAllEffects）
		// + usingConvertsTo(本材质空桶)（USE_REMAINDER，非创造消费时返桶）；营养走既有 MiteFoodValues/FoodPropertiesMixin。
		net.minecraft.world.food.FoodProperties milkFood = new net.minecraft.world.food.FoodProperties.Builder()
				.nutrition(0).saturationModifier(0.0F).build();
		MiteAncientMetalBucket milk = new MiteAncientMetalBucket(new Item.Properties()
				.setId(key("bucket_ancient_metal_milk")).stacksTo(1)
				.food(milkFood, net.minecraft.world.item.component.Consumables.MILK_BUCKET),
				MiteAncientMetalBucket.Content.MILK);
		register("bucket_ancient_metal_milk", milk);
		BUCKETS.put(MiteAncientMetalBucket.Content.MILK, milk);
		bucket("bucket_ancient_metal_stone", MiteAncientMetalBucket.Content.STONE, 1);
		// canonical yi:3-8：setFoodValue(0,4,true,false,false) + setAlwaysEdible（营养/蛋白数值供既有消费链读取）。
		com.mite.food.MiteFoodValues.registerAlwaysEdible("mite:bucket_ancient_metal_milk", 0, 4, 0, true, false, false);
		// 注：`MiteAncientMetalDispenser.register()` **不在此调用** —— 它需 `MiteMetalBuckets.register()`
		// 先完成（铜/银/金/秘银/艾德曼族），否则 `itemFor(metal,·)` 返回 null。现由 `MiteMod.onInitialize`
		// 在两族注册之后统一调用（2026-10-14 第 7 例 NPE 修复）。
	}
}
