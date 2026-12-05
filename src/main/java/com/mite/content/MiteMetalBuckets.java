package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.EnumMap;
import java.util.Map;

/**
 * S1-066 C4：R196 金属桶族（canonical {@code wr}/{@code yi} extends {@code ItemVessel}）——除古金属族外
 * 的 6 个材质族内容注册（铜/银/金/秘银/艾德曼 + 铁石桶）。
 *
 * <p><b>canonical 注册（{@code yc}）</b>：
 * <ul>
 *   <li>铜 {@code yc:368/374/380/386/501}（886/892/898/904/975）；
 *       银 887/893/899/905/976；金 888/894/900/906/977；秘银 889/895/901/907/979；
 *       艾德曼 890/896/902/908/980；古金属 891/897/903/909/981（古金属族已在
 *       {@link MiteAncientMetalItems} 注册）。</li>
 *   <li><b>铁</b>：{@code yc:66-68/76} 空/水/岩浆/牛奶 = <b>原版物品</b>（id 69/70/71/79，
 *       本类仅登记其映射，不重复注册）；{@code yc:504} 石桶 = id 978（端口新增 {@code mite:bucket_iron_stone}）。</li>
 * </ul>
 *
 * <p><b>堆叠/部件</b>：空桶 8、满桶 1（{@code ItemVessel:6-16}）；空/水/岩浆/石分量难度 25
 * （{@code wr:14}），牛奶 100（{@code yi:8}）；岩浆桶燃料 3200 / 热度 3（{@code wr:264-271}）。
 */
public final class MiteMetalBuckets {
	private MiteMetalBuckets() {
	}

	private static final Map<MiteBucketMetal, Map<MiteAncientMetalBucket.Content, Item>> BUCKETS =
			new EnumMap<>(MiteBucketMetal.class);

	private static final MiteBucketMetal[] NEW_METALS = {
			MiteBucketMetal.COPPER, MiteBucketMetal.SILVER, MiteBucketMetal.GOLD,
			MiteBucketMetal.MITHRIL, MiteBucketMetal.ADAMANTIUM
	};

	private static void put(MiteBucketMetal metal, MiteAncientMetalBucket.Content content, Item item) {
		BUCKETS.computeIfAbsent(metal, k -> new EnumMap<>(MiteAncientMetalBucket.Content.class)).put(content, item);
	}

	/** 材质+内容 → 已注册 Item（同材质 peer 转换用；不回退默认桶）。 */
	public static Item itemFor(MiteBucketMetal metal, MiteAncientMetalBucket.Content content) {
		if (metal == MiteBucketMetal.ANCIENT_METAL) {
			return MiteAncientMetalItems.itemFor(content);
		}
		Map<MiteAncientMetalBucket.Content, Item> family = BUCKETS.get(metal);
		return family == null ? null : family.get(content);
	}

	public static void register() {
		// canonical yc:66-79：铁桶 空/水/岩浆/牛奶 = 原版物品（不重复注册）。
		put(MiteBucketMetal.IRON, MiteAncientMetalBucket.Content.EMPTY, Items.BUCKET);
		put(MiteBucketMetal.IRON, MiteAncientMetalBucket.Content.WATER, Items.WATER_BUCKET);
		put(MiteBucketMetal.IRON, MiteAncientMetalBucket.Content.LAVA, Items.LAVA_BUCKET);
		put(MiteBucketMetal.IRON, MiteAncientMetalBucket.Content.MILK, Items.MILK_BUCKET);
		// canonical yc:504：铁石桶（id 978）为本族唯一端口新增物品。
		registerItem(MiteBucketMetal.IRON, "bucket_iron_stone", MiteAncientMetalBucket.Content.STONE, 1);

		for (MiteBucketMetal metal : NEW_METALS) {
			registerFamily(metal);
		}
	}

	private static void registerFamily(MiteBucketMetal metal) {
		String name = metal.textureName();
		registerItem(metal, "bucket_" + name, MiteAncientMetalBucket.Content.EMPTY, 8);
		registerItem(metal, "bucket_" + name + "_water", MiteAncientMetalBucket.Content.WATER, 1);
		registerLava(metal, "bucket_" + name + "_lava");
		registerMilk(metal, "bucket_" + name + "_milk");
		registerItem(metal, "bucket_" + name + "_stone", MiteAncientMetalBucket.Content.STONE, 1);
	}

	private static void registerItem(MiteBucketMetal metal, String name, MiteAncientMetalBucket.Content content,
			int stacksTo) {
		MiteAncientMetalBucket item = new MiteAncientMetalBucket(
				new Item.Properties().setId(key(name)).stacksTo(stacksTo), metal, content);
		register(name, item);
		put(metal, content, item);
	}

	/** canonical {@code wr:264-271}：岩浆桶 getBurnTime=3200、getHeatLevel=3。 */
	private static void registerLava(MiteBucketMetal metal, String name) {
		MiteAncientMetalBucket item = new MiteAncientMetalBucket(new Item.Properties()
				.setId(key(name)).stacksTo(1)
				.component(DataComponents.COOKING_FUEL,
						new net.minecraft.world.item.component.CookingFuel(
								new net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt.Constant(3200),
								new net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat.Constant(1.0F))),
				metal, MiteAncientMetalBucket.Content.LAVA);
		register(name, item);
		put(metal, MiteAncientMetalBucket.Content.LAVA, item);
	}

	/** canonical {@code yi:3-18}：牛奶桶 setFoodValue(0,4,true,false,false)+setAlwaysEdible+setAnimalProduct。 */
	private static void registerMilk(MiteBucketMetal metal, String name) {
		net.minecraft.world.food.FoodProperties milkFood = new net.minecraft.world.food.FoodProperties.Builder()
				.nutrition(0).saturationModifier(0.0F).build();
		MiteAncientMetalBucket item = new MiteAncientMetalBucket(new Item.Properties()
				.setId(key(name)).stacksTo(1)
				.food(milkFood, net.minecraft.world.item.component.Consumables.MILK_BUCKET),
				metal, MiteAncientMetalBucket.Content.MILK);
		register(name, item);
		put(metal, MiteAncientMetalBucket.Content.MILK, item);
		com.mite.food.MiteFoodValues.registerAlwaysEdible("mite:" + name, 0, 4, 0, true, false, false);
	}

	private static void register(String name, Item item) {
		ResourceKey<Item> key = key(name);
		Registry.register(BuiltInRegistries.ITEM, key, item);
	}

	private static ResourceKey<Item> key(String name) {
		return ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", name));
	}
}
