package com.mite.content;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** 读取物品上指定 MITE 附魔（命名空间 id）的等级。 */
public final class MiteEnchantments {
	private MiteEnchantments() {
	}

	/** R196 {@code aau.getExperienceCost(enchantment_levels):94-96} = {@code levels × 100}（附魔台/铁砧消耗经验）。 */
	public static int experienceCost(int enchantmentLevels) {
		return enchantmentLevels * 100;
	}

	public static int itemLevel(ItemStack stack, String id) {
		if (stack.isEmpty()) {
			return 0;
		}

		ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);

		for (var entry : enchantments.entrySet()) {
			if (entry.getKey() instanceof net.minecraft.core.Holder.Reference<?> ref && idMatches(ref.key().identifier(), id)) {
				return entry.getIntValue();
			}
		}

		return 0;
	}

	/** 2026-11-11 OPT-05..08: allocation-free "namespace:path".equals(id). */
	private static boolean idMatches(net.minecraft.resources.Identifier identifier, String id) {
		String ns = identifier.getNamespace();
		String path = identifier.getPath();
		int n = ns.length();
		return id.length() == n + 1 + path.length() && id.charAt(n) == ':'
				&& id.startsWith(ns) && id.endsWith(path);
	}

	/** of:2651-2657: a carriable block, an enchanted tool and an effective tool. */
	public static boolean canSilkHarvestBlock(net.minecraft.world.level.block.state.BlockState state,
			net.minecraft.world.item.ItemInstance tool) {
		if (!(tool instanceof ItemStack stack) || !MiteBlockCarryable.canBeCarried(state)
				|| itemLevel(stack, "minecraft:silk_touch") <= 0) {
			return false;
		}
		var stats = MiteToolStats.of(stack);
		return stats != null && MiteToolStats.isEffective(stats, state);
	}

	/** R196 {@code aaw.getEnchantmentLevelFraction(enchant, stack):41-47} = {@code level / maxLevel}。 */
	public static float levelFraction(ItemStack stack, String id, int maxLevel) {
		return (float) itemLevel(stack, id) / (float) maxLevel;
	}

	/** R196 {@code aaw.getEnchantmentLevelFractionOfInteger(enchant, n)} = {@code round(n × level/maxLevel)}。 */
	public static int levelFractionOfInteger(ItemStack stack, String id, int maxLevel, int n) {
		return Math.round((float) n * levelFraction(stack, id, maxLevel));
	}
}
