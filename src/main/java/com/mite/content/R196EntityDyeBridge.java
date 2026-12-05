package com.mite.content;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Entity-local identities from xl/rz/sf and ann.j_: subtype -> (~subtype & 15). */
public final class R196EntityDyeBridge {
	private R196EntityDyeBridge() {
	}

	public static DyeColor materialColor(ItemStack stack) {
		if (stack.isEmpty()) return null;
		if (stack.is(Items.INK_SAC)) return DyeColor.BLACK;
		if (stack.is(Items.COCOA_BEANS)) return DyeColor.BROWN;
		if (stack.is(Items.LAPIS_LAZULI)) return DyeColor.BLUE;
		if (stack.is(Items.BONE_MEAL)) return DyeColor.WHITE;
		return null;
	}
}
