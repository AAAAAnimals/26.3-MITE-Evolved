package com.mite.content;

import java.util.Set;

import com.mite.player.MitePlayerData;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * R196 {@code uf.isIngestionForbiddenByCurse(ingestable_item, subtype):1856-1864} 的物品分类与诅咒门。
 *
 * <pre>
 * if (item.isAnimalProduct() &amp;&amp; hasCurse(cannot_eat_animals, true)) return true;
 * else return item.isPlantProduct() &amp;&amp; hasCurse(cannot_eat_plants, true) ? true
 *      : item.isDrinkable(subtype) &amp;&amp; hasCurse(cannot_drink, true) &amp;&amp; item != bottleOfDisenchanting;
 * </pre>
 *
 * <p>R196 的动物/植物/可饮用标志由物品注册时逐项设定（{@code yc.*.setAnimalProduct()/setPlantProduct()}、
 * {@code ItemMeat} 构造内 {@code setAnimalProduct()}、{@code ItemBowl} 逐实例）。此处按其 R196 物品 id 归类
 * （动物：所有 {@code ItemMeat}＝猪/牛/鸡/羊/鱼/腐肉/蠕虫 + 奶酪 + 奶 + 含肉碗；植物：果实/谷物/蔬菜/糖等；
 * 可饮用：药水/奶/奶碗与 {@code bottleOfDisenchanting}；祛魔瓶在学习诅咒后才显式放行）。
 *
 * <p><b>实现状态（O-133/O-134 已落地）</b>：可饮性**不再靠白名单**——`DERIVED_DRINKABLE` 由
 * `data/mite/reference/r196_item_materials.tsv` × `port_to_r196_ids.tsv` 机械导出
 * （容器 bucket/bowl 且内容物材质可饮 water/milk、汤汁碗、药水），即 `ItemVessel.isDrinkable:46-49` /
 * `ItemBowl.isDrinkable:191` / `yp.isDrinkable:82-85` 的端口等价；`uf:1862` 的 `bottleOfDisenchanting` 显式放行；
 * 已移除的原版 id（如 `minecraft:mushroom_stew`）不入集合，R196 载体走 `mite:bowl_mushroom_stew`。
 * 守卫：`Mainline03FoodCurseDrinkCheck`（同源重算相等 + 负例点名）。
 */
public final class MiteFoodCurses {
	private MiteFoodCurses() {
	}

	private static final Set<String> ANIMAL = Set.of(
			// ItemMeat：构造内 setAnimalProduct
			"minecraft:porkchop", "minecraft:cooked_porkchop",
			"minecraft:beef", "minecraft:cooked_beef",
			"minecraft:chicken", "minecraft:cooked_chicken",
			"minecraft:mutton", "minecraft:cooked_mutton",
			"minecraft:cod", "minecraft:cooked_cod",
			// O-022（2026-10-16）：`minecraft:salmon`/`cooked_salmon` 已在 `mite/remove_items.txt:956/235` 注销
			// ⇒ 移除该两个死引用（R196 无这两种鱼）。
			"minecraft:rotten_flesh",
			"minecraft:spider_eye", // R196 yc:119-124 spiderEye.setAnimalProduct()
			"minecraft:egg", // xm:3-7: food with setAnimalProduct().
			"mite:worm_raw", "mite:worm_cooked",
			// yc 显式
			"mite:cheese", "minecraft:milk_bucket", "mite:bowl_milk",
			"mite:bucket_ancient_metal_milk", // R196 yi（ItemVessel）构造 setAnimalProduct()（yc:386-391）
			// C4：铜/银/金/秘银/艾德曼牛奶桶（同为 yi extends ItemVessel，yc:386-391 各材质）
			"mite:bucket_copper_milk", "mite:bucket_silver_milk", "mite:bucket_gold_milk",
			"mite:bucket_mithril_milk", "mite:bucket_adamantium_milk",
			"minecraft:pumpkin_pie",
			"mite:bowl_beef_stew", "mite:bowl_chicken_soup", "mite:bowl_ice_cream",
			"mite:bowl_cream_of_mushroom_soup", "mite:bowl_cream_of_vegetable_soup",
			"mite:bowl_mashed_potato", "mite:bowl_cereal");

	private static final Set<String> PLANT = Set.of(
			"minecraft:apple", "minecraft:bread", "minecraft:sugar", "minecraft:cookie",
			// xy:3-8 and yw:5-23 retain the plant flag, including always-edible gold apples.
			"minecraft:golden_apple", "minecraft:enchanted_golden_apple",
			"minecraft:wheat_seeds", "minecraft:pumpkin_seeds", "minecraft:melon_seeds", "minecraft:nether_wart",
			"minecraft:melon_slice",
			"minecraft:carrot", "minecraft:golden_carrot", "minecraft:potato",
			"minecraft:baked_potato", "minecraft:poisonous_potato",
			"minecraft:pumpkin_pie",
			"mite:dough", "mite:chocolate", "mite:orange", "mite:banana", "mite:blueberries", "mite:onion",
			"mite:bowl_mushroom_stew", "mite:bowl_beef_stew", "mite:bowl_chicken_soup",
			"mite:bowl_vegetable_soup", "mite:bowl_ice_cream", "mite:bowl_salad",
			"mite:bowl_cream_of_mushroom_soup", "mite:bowl_cream_of_vegetable_soup",
			"mite:bowl_pumpkin_soup", "mite:bowl_mashed_potato", "mite:bowl_sorbet",
			"mite:bowl_porridge", "mite:bowl_cereal");

	/**
	 * R196 可饮性的**判据**（不是白名单）：{@code ItemVessel.isDrinkable(subtype):46-49} =
	 * {@code getContents() != null && getContents().isDrinkable()}，即「容器内容物材质可饮」；
	 * {@code akc.setDrinkable:219-220} 只赋予 water（{@code akc:48}）与 milk（{@code akc:74}）；
	 * 汤汁由 {@code ItemBowl.isDrinkable:191}（contents instanceof MaterialSoup || MaterialStew）；
	 * {@code yp.isDrinkable:82-85} 令药水可饮。
	 *
	 * <p>下表由 `data/mite/reference/r196_item_materials.tsv`（R196 物品材质 + ref_name）与
	 * `data/mite/reference/port_to_r196_ids.tsv`（port item → R196 item）**机械导出**：
	 * (materials 含 water/milk 且属 bucket/bowl 容器) ∪ (汤汁碗) ∪ (potion)。
	 * 桶系因此由**同一条判据**全覆盖，不再依赖人工补名单。
	 * 守卫 `Mainline03FoodCurseDrinkCheck` 会从同一对 TSV 重算并断言本表完整（负例：删一条必须 FAIL 点名）。
	 */
	private static final Set<String> DERIVED_DRINKABLE = Set.of(
			"minecraft:bowl_beef_stew", // R196 932 beefStew
			"minecraft:bowl_chicken_soup", // R196 933 chickenSoup
			"minecraft:bowl_cream_of_mushroom_soup", // R196 959 creamOfMushroomSoup
			"minecraft:bowl_cream_of_vegetable_soup", // R196 960 creamOfVegetableSoup
			"minecraft:bowl_milk", // R196 910 bowlMilk
			"minecraft:bowl_mushroom_stew", // R196 26 mushroomStew
			"minecraft:bowl_pumpkin_soup", // R196 961 pumpkinSoup
			"minecraft:bowl_vegetable_soup", // R196 934 vegetableSoup
			"minecraft:bowl_water", // R196 911 bowlWater
			"minecraft:bucket_adamantium_milk", // R196 908 bucketAdamantiumMilk
			"minecraft:bucket_adamantium_water", // R196 896 bucketAdamantiumWater
			"minecraft:bucket_ancient_metal_milk", // R196 909 bucketAncientMetalMilk
			"minecraft:bucket_ancient_metal_water", // R196 897 bucketAncientMetalWater
			"minecraft:bucket_copper_milk", // R196 904 bucketCopperMilk
			"minecraft:bucket_copper_water", // R196 892 bucketCopperWater
			"minecraft:bucket_gold_milk", // R196 906 bucketGoldMilk
			"minecraft:bucket_gold_water", // R196 894 bucketGoldWater
			"minecraft:bucket_iron_milk", // R196 79 milk
			"minecraft:bucket_iron_water", // R196 70 bucketWater
			"minecraft:bucket_mithril_milk", // R196 907 bucketMithrilMilk
			"minecraft:bucket_mithril_water", // R196 895 bucketMithrilWater
			"minecraft:bucket_silver_milk", // R196 905 bucketSilverMilk
			"minecraft:bucket_silver_water", // R196 893 bucketSilverWater
			"minecraft:bucket_water", // R196 70 bucketWater
			"minecraft:milk_bucket", // R196 79 milk
			"minecraft:potion", // R196 117 potion
			"minecraft:water_bucket", // R196 70 bucketWater
			"mite:bowl_beef_stew", // R196 932 beefStew
			"mite:bowl_chicken_soup", // R196 933 chickenSoup
			"mite:bowl_cream_of_mushroom_soup", // R196 959 creamOfMushroomSoup
			"mite:bowl_cream_of_vegetable_soup", // R196 960 creamOfVegetableSoup
			"mite:bowl_milk", // R196 910 bowlMilk
			"mite:bowl_mushroom_stew", // R196 26 mushroomStew
			"mite:bowl_pumpkin_soup", // R196 961 pumpkinSoup
			"mite:bowl_vegetable_soup", // R196 934 vegetableSoup
			"mite:bowl_water", // R196 911 bowlWater
			"mite:bucket_adamantium_milk", // R196 908 bucketAdamantiumMilk
			"mite:bucket_adamantium_water", // R196 896 bucketAdamantiumWater
			"mite:bucket_ancient_metal_milk", // R196 909 bucketAncientMetalMilk
			"mite:bucket_ancient_metal_water", // R196 897 bucketAncientMetalWater
			"mite:bucket_copper_milk", // R196 904 bucketCopperMilk
			"mite:bucket_copper_water", // R196 892 bucketCopperWater
			"mite:bucket_gold_milk", // R196 906 bucketGoldMilk
			"mite:bucket_gold_water", // R196 894 bucketGoldWater
			"mite:bucket_iron_milk", // R196 79 milk
			"mite:bucket_iron_water", // R196 70 bucketWater
			"mite:bucket_mithril_milk", // R196 907 bucketMithrilMilk
			"mite:bucket_mithril_water", // R196 895 bucketMithrilWater
			"mite:bucket_silver_milk", // R196 905 bucketSilverMilk
			"mite:bucket_silver_water", // R196 893 bucketSilverWater
			"mite:bucket_water", // R196 70 bucketWater
			"mite:l_beef_stew_bow", // R196 932 beefStew
			"mite:l_chicken_soup_bow", // R196 933 chickenSoup
			"mite:l_cream_of_mushroom_soup_bow", // R196 959 creamOfMushroomSoup
			"mite:l_cream_of_vegetable_soup_bow", // R196 960 creamOfVegetableSoup
			"mite:l_milk_bow", // R196 910 bowlMilk
			"mite:l_mushroom_stew_bow", // R196 26 mushroomStew
			"mite:l_pumpkin_soup_bow", // R196 961 pumpkinSoup
			"mite:l_vegetable_soup_bow", // R196 934 vegetableSoup
			"mite:l_water_bow", // R196 911 bowlWater
			"mite:potion" // R196 117 potion
			);

	private static boolean contains(Set<String> set, ItemStack stack) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return id != null && set.contains(id.toString());
	}

	/** R196 {@code uf.isIngestionForbiddenByCurse:1856-1864}。 */
	public static boolean forbiddenByCurse(Player player, ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}

		MitePlayerData data = (MitePlayerData) player;

		if (contains(ANIMAL, stack) && data.mite$hasCurse(MiteCurse.CANNOT_EAT_ANIMALS, true)) {
			return true;
		}

		if (contains(PLANT, stack) && data.mite$hasCurse(MiteCurse.CANNOT_EAT_PLANTS, true)) {
			return true;
		}

		// uf:1862 queries/learns cannot_drink BEFORE allowing bottleOfDisenchanting.
		if (isDrinkable(stack) && data.mite$hasCurse(MiteCurse.CANNOT_DRINK, true)
				&& stack.getItem() != MiteMisc.ITEMS.get("bottle_of_disenchanting")) {
			return true;
		}

		return false;
	}

	/** yc.isDrinkable plus ItemBottleOfDisenchanting override; uf:1862's exception follows learning above. */
	private static boolean isDrinkable(ItemStack stack) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return false;
		}

		if (stack.getItem() == MiteMisc.ITEMS.get("bottle_of_disenchanting")) {
			return true; // ItemBottleOfDisenchanting.isDrinkable:25-26.
		}

		return DERIVED_DRINKABLE.contains(id.toString());
	}
}
