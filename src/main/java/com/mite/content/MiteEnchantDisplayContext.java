package com.mite.content;

import net.minecraft.world.item.ItemStack;

/**
 * R196 附魔名「随持有物品变化」的上下文（{@code EnchantmentPiercing.java:6-9} 的 {@code Cleaving}、
 * {@code aar.java:6-9} 的 {@code Slaying}）：现代 {@code Enchantment.getFullname(Holder,int)} 没有物品参数，
 * 故由 {@code R196EnchantNameMixin} 在 {@code ItemStack.addDetailsToTooltip} 期间置入当前物品栈，
 * {@code R196EnchantNameOverrideMixin} 在该窗口内按物品类别改写名称。
 */
public final class MiteEnchantDisplayContext {
	private static final ThreadLocal<ItemStack> CURRENT = new ThreadLocal<>();

	private MiteEnchantDisplayContext() {
	}

	public static void enter(ItemStack stack) {
		CURRENT.set(stack);
	}

	public static void exit() {
		CURRENT.remove();
	}

	public static ItemStack current() {
		return CURRENT.get();
	}

	/** R196 {@code ya}（斧族）：{@code ItemAxe}/{@code ItemBattleAxe}/{@code ItemHatchet}。 */
	public static boolean isR196AxeFamily(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}

		MiteToolStats.Tool tool = MiteToolStats.of(stack);
		return tool != null
				&& ("axe".equals(tool.type()) || "battleaxe".equals(tool.type()) || "hatchet".equals(tool.type()));
	}
}
