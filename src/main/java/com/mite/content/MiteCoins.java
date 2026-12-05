package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * R196 ItemCoin / RecipesMITE:278–287：金属粒与固定经验通过合成铸币，拆币返还。
 */
public final class MiteCoins {
	private MiteCoins() {
	}

	public static final Map<String, Item> COINS = new LinkedHashMap<>();

	private static void coin(String name, int capacity) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", name));
		Item item = new MiteCoinItem(new Item.Properties().setId(key), capacity);
		Registry.register(BuiltInRegistries.ITEM, key, item);
		COINS.put(name, item);
	}

	public static void register() {
		// R196 ItemCoin.getExperienceValue:13-21 copper 5, silver 25, gold 100, ancient_metal 500, mithril 2500, adamantium 10000.
		coin("copper_coin", 5);
		coin("silver_coin", 25);
		coin("gold_coin", 100);
		coin("ancient_metal_coin", 500);
		coin("mithril_coin", 2500);
		coin("adamantium_coin", 10000);
	}
}
