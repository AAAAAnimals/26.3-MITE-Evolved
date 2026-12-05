package com.mite.content;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Exact wh identities: yc:43-58 native16 and yc:291-342 ported52, not Equippable or suffix matching. */
public final class W07R196ArmorIdentity {
	private W07R196ArmorIdentity() { }

	private static final String[] MATERIALS = {
		"copper", "silver", "gold", "rusted_iron", "mithril", "adamantium", "ancient_metal"
	};
	private static final String[] TYPES = {"helmet", "chestplate", "leggings", "boots"};

	public static boolean isArmor(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return false;
		Item item = stack.getItem();
		if (item == Items.LEATHER_HELMET || item == Items.LEATHER_CHESTPLATE
				|| item == Items.LEATHER_LEGGINGS || item == Items.LEATHER_BOOTS
				|| item == Items.CHAINMAIL_HELMET || item == Items.CHAINMAIL_CHESTPLATE
				|| item == Items.CHAINMAIL_LEGGINGS || item == Items.CHAINMAIL_BOOTS
				|| item == Items.IRON_HELMET || item == Items.IRON_CHESTPLATE
				|| item == Items.IRON_LEGGINGS || item == Items.IRON_BOOTS
				|| item == Items.GOLDEN_HELMET || item == Items.GOLDEN_CHESTPLATE
				|| item == Items.GOLDEN_LEGGINGS || item == Items.GOLDEN_BOOTS) return true;
		// MiteArmor:128-163 registers exactly these plain/chain keys. Do not snapshot the
		// map during class initialization: it is populated later by MiteArmor.register.
		for (String material : MATERIALS) {
			for (String type : TYPES) {
				String key = material + "_" + type;
				if (!material.equals("gold") && item == MiteArmor.ARMOR.get(key)) return true;
				if (item == MiteArmor.ARMOR.get(key + "_chain")) return true;
			}
		}
		return false;
	}
}
