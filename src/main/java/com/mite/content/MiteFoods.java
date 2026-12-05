package com.mite.content;

import com.mite.food.MiteFoodValues;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;

/**
 * MITE 特有食物注册（可进食）。数值出处：反编译 {@code yc.java} 的 {@code setFoodValue}。
 * 资源由 {@code reference/gen_mite_foods.ps1} 生成。
 */
public final class MiteFoods {
	public static Item ONION_ITEM;

	/** R196 {@code yc.java:499} {@code fishLargeRaw}（O-184 rx 的猫驯服第二食物；见 {@link #register()} 注释）。 */
	public static Item FISH_LARGE_RAW;
	private MiteFoods() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("mite", path);
	}

	private static Item register(String name, int satiation, int nutrition, int sugar,
			boolean protein, boolean fats, boolean phyto) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		FoodProperties food = new FoodProperties.Builder().nutrition(Math.max(0, nutrition)).saturationModifier(0.0F).build();
		Item.Properties properties = new Item.Properties().setId(key);
		if (name.equals("bowl_pumpkin_soup")) {
			properties.food(food, net.minecraft.world.item.component.Consumables.DEFAULT_DRINK);
		} else {
			properties.food(food);
		}
		// ItemBowl/ItemVessel：满碗堆叠4，使用完成转换为空碗，不能把容器一起吃掉。
		if (name.startsWith("bowl_")) properties.stacksTo(4).usingConvertsTo(miteBowl);
		Item item = new Item(properties);
		Registry.register(BuiltInRegistries.ITEM, key, item);
		MiteFoodValues.register("mite:" + name, satiation, nutrition, sugar, protein, fats, phyto);
		return item;
	}

	public static void register() {
		registerEmptyBowl();
		// 加工食品
		register("cheese", 3, 3, 0, true, false, false);
		register("dough", 6, 2, 0, false, false, false);
		register("chocolate", 3, 3, 1000, false, false, false);
		// 水果
		register("orange", 2, 1, 1000, false, false, true);
		register("banana", 2, 1, 1000, false, false, true);
		register("blueberries", 1, 1, 1000, false, false, true);
		// 蠕虫（canonical ItemMeat:4-7 参数序 = (id, satiation, nutrition, has_essential_fats, is_cooked, texture)，
		// 且 super(...) 硬编码 protein=true、phytonutrients=false）
		register("worm_raw", 0, 1, 0, true, false, false);
		// wormCooked = new ItemMeat(1025, 1, 1, false, true, ...) ⇒ **has_essential_fats=false**（熟制仅改 is_cooked）。
		register("worm_cooked", 1, 1, 0, true, false, false);
		// O-184(rx)：canonical `yc.java:499-500` 的**大马哈鱼**（R196 自有 id 973/974，非原版生鱼）——
		// `fishLargeRaw = new ItemMeat(973, 5, 5, true, false, "fish_salmon_raw")`、
		// `fishLargeCooked = new ItemMeat(974, 10, 10, true, true, "fish_salmon_cooked")`
		// ⇒ 贴图逐字节取 R196 原包 `assets/minecraft/textures/items/food/fish_salmon_{raw,cooked}.png`。
		// 二者是 O-184 `rx` 猫驯服第二食物（`rx:190 food == yc.fishLargeRaw`）的载体，
		// 也是 `MiteSmelting` 既有 raw→cooked 映射（`:114`）的目标，此前**只有引用、没有物品**。
		FISH_LARGE_RAW = register("fish_large_raw", 5, 5, 0, true, true, false);
		register("fish_large_cooked", 10, 10, 0, true, true, false);
		// 汤类（碗装）
		// yc:27-30，ItemBowl.setFoodValue(2,4,false,false,false)+setPlantProduct
		register("bowl_mushroom_stew", 2, 4, 0, false, false, false);
		register("bowl_beef_stew", 16, 16, 0, true, false, true);
		register("bowl_chicken_soup", 10, 10, 0, true, false, true);
		register("bowl_vegetable_soup", 6, 6, 0, false, false, true);
		register("bowl_pumpkin_soup", 1, 2, 0, false, false, true);
		register("bowl_salad", 1, 1, 0, false, false, true);
		register("bowl_cream_of_mushroom_soup", 3, 5, 0, true, false, false);
		register("bowl_cream_of_vegetable_soup", 7, 7, 0, true, false, true);
		register("bowl_mashed_potato", 12, 8, 0, true, false, false);
		register("bowl_ice_cream", 5, 4, 1000, true, false, false);
		register("bowl_sorbet", 4, 2, 2000, false, false, true);
		register("bowl_porridge", 4, 2, 2000, false, false, true);
		register("bowl_cereal", 4, 2, 1000, true, false, false);
		// R196 yc.java:26 G（空碗，contents=null → max_stack_size_empty=16）
		// R196 yc.java:392-397 bowlMilk：setFoodValue(0,1,true,false,false) + setAnimalProduct + setAlwaysEdible
		registerBowlMilk();
		registerBowlWater();
		registerOnion();
	}

	private static void registerOnion() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("onion"));
		Item item = new MiteOnionItem(new Item.Properties().setId(key)
				.food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.0F).build()));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		ONION_ITEM = item;
		MiteFoodValues.register("mite:onion", 1, 1, 0, false, false, true);
	}

	/** R196 {@code yc.java:26} {@code G}：空碗（contents=null，{@code ItemVessel.java:9-10} 用 max_stack_size_empty=16，vanilla bowl 贴图）。 */
	static Item miteBowl;
	static Item waterBowl;

	private static void registerEmptyBowl() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("bowl"));
		Item item = new MiteBowlItem(new Item.Properties().setId(key).stacksTo(16), false);
		Registry.register(BuiltInRegistries.ITEM, key, item);
		miteBowl = item;
	}

	/**
	 * R196 {@code yc.java:392-397} {@code bowlMilk}：satiation 0 / nutrition 1 / protein / 非脂肪 / 非植物，
	 * {@code setAnimalProduct} + {@code setAlwaysEdible}（{@code uf.java:1907-1908} 无视饱食营养上限）；
	 * 饮用时清空状态效果（{@code ItemBowl.onItemUseFinish} 对 milk 调 {@code player.aK()}）并退还空碗。
	 *
	 * <p>堆叠上限：{@code ItemBowl.java:3} 传 {@code super(...,1,16,4,...)}，{@code ItemVessel.java:6-15}
	 * 在 contents 非空时用 {@code max_stack_size_full=4} → **装满的碗堆叠 4**（{@code yc.java:392-397} 无覆盖）。
	 *
	 * <p>转换调用链：{@code ItemVessel.java:14 this.a(this.getEmptyVessel())} +
	 * {@code ItemVessel.java:65-76 getEmptyVessel()/getItemProducedOnItemUseFinish()} → 空碗 {@code G}；
	 * 现代等价 {@code usingConvertsTo(mite:bowl)}。
	 */
	private static void registerBowlMilk() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("bowl_milk"));
		FoodProperties food = new FoodProperties.Builder().nutrition(1).saturationModifier(0.0F).build();
		Item item = new Item(new Item.Properties().setId(key)
				.food(food, net.minecraft.world.item.component.Consumables.MILK_BUCKET)
				.usingConvertsTo(miteBowl)
				// SF-0032（2026-10-25 修）：canonical `wd.java:104-135` 合成结果槽按格退还容器物
				// （`ItemVessel.java:9-15` 的 getEmptyVessel = 空碗）；`usingConvertsTo` 只影响**使用**（USE_REMAINDER），
				// 手工合成走的是 `craftRemainder`（modern `CraftingRecipe.getRemainingItems`）⇒ 两者都要给。
				.craftRemainder(miteBowl)
				.stacksTo(4));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		MiteFoodValues.registerAlwaysEdible("mite:bowl_milk", 0, 1, 0, true, false, false);
	}

	/**
	 * R196 {@code yc.java:398} {@code bowlWater}：{@code new ItemBowl(911, akc.h, "bowl_water").a(G).b("bowlWater")}
	 * —— 内容物为水（{@code akc.h}），**不是食物**（{@code ItemVessel.isEatable} = {@code contents.isEdible()} = false）；
	 * 满碗堆叠 4（{@code ItemBowl.java:3} 的 {@code max_stack_size_full=4}）。贴图取 R196 原包
	 * {@code textures/items/bowls/bowl_water.png}（与 {@code bowl_milk.png} 同目录）。
	 *
	 * <p><b>已接</b>：{@code MiteBowlItem} 交付 {@code ItemBowl.onItemRightClick:35-79} 的**装水**（空碗点水）
	 * 与**浇灌农田**（水碗点农田/农田上的作物-瓜茎-蘑菇，{@code aof.fertilize:237-252} → {@code aof.water}）。
	 * <b>登记缺口（未接）</b>：水碗灭火、下界蒸发 FX、瓶装水（{@code yp.isBottleOfWater}）的同一分支。
	 */
	private static void registerBowlWater() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("bowl_water"));
		Item item = new MiteBowlItem(new Item.Properties().setId(key).stacksTo(4).usingConvertsTo(miteBowl).craftRemainder(miteBowl), true);
		Registry.register(BuiltInRegistries.ITEM, key, item);
		waterBowl = item;
	}
}
