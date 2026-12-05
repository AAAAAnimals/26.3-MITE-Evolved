package com.mite.content;

import net.minecraft.world.item.Item;

/** R196 ItemCoin:6,11–21: fixed-value coins; conversion occurs in crafting, never right-click. */
public class MiteCoinItem extends Item {
	private final int capacity;

	public MiteCoinItem(Item.Properties properties, int capacity) {
		super(properties.stacksTo(64));
		this.capacity = capacity;
	}

	public int experienceValue() {
		return this.capacity;
	}
}
