package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * R196 物品「破坏反馈 / 合成反馈」属性（canonical {@code yc} / {@code wh} / {@code xx}）。
 *
 * <p>canonical（逐行）：
 * <ul>
 *   <li>{@code yc.java:1538-1540} {@code public boolean hasBreakingEffect() { return true; }}（基础物品恒 true）；
 *       {@code yc.java:1542-1544} {@code hasCraftingEffect() { return this.hasBreakingEffect(); }}；</li>
 *   <li>{@code wh.java:288-291}（护甲基类）{@code hasBreakingEffect() { return !this.isLeather(); }}；
 *       ⇒ {@code wh.hasCraftingEffect()} 经动态分派亦为 {@code !isLeather()}；</li>
 *   <li>{@code xx.java:96-98}（食物基类）{@code hasCraftingEffect() { return this == cheese ? false : super.hasCraftingEffect(); }}
 *       ⇒ 食物除 {@code cheese} 外同基类（true）。</li>
 * </ul>
 * 全 canonical 仅上述 3 个类覆写这两个方法（grep 实证）⇒ 端口等价 = 「非皮革护甲」∧「非奶酪」。
 *
 * <p><b>用途（#37 消费者）</b>：R196 {@code MITEContainerCrafting:84-90}（合成中每 5 tick、1/5 概率、
 * 且产物 {@code hasCraftingEffect()} 时广播 crafting FX）与 {@code og:1526}/{@code uf:743}（破坏反馈）。
 *
 * <p>新增类 ⇒ 随 #37 批次登记启动期欠账（本类本身无副作用，仅谓词）。**未游戏验证不标 ✅。**
 */
public final class MiteItemEffects {
	private MiteItemEffects() {
	}

	/** canonical {@code yc:1538}（基础 true）+ {@code wh:291}（护甲 = {@code !isLeather()}）。 */
	public static boolean hasBreakingEffect(ItemStack stack) {
		return !isLeatherArmor(stack);
	}

	/** canonical {@code yc:1542} = {@code hasBreakingEffect()}；{@code xx:96} 食物除 {@code cheese} 外同基类。 */
	public static boolean hasCraftingEffect(ItemStack stack) {
		return hasBreakingEffect(stack) && !isCheese(stack);
	}

	/** canonical {@code wh.isLeather()}`：R196 皮革甲复用**原版**皮革甲 id ⇒ 端口按原版四件判定。 */
	private static boolean isLeatherArmor(ItemStack stack) {
		return stack.is(Items.LEATHER_HELMET) || stack.is(Items.LEATHER_CHESTPLATE)
				|| stack.is(Items.LEATHER_LEGGINGS) || stack.is(Items.LEATHER_BOOTS);
	}

	/** canonical {@code xx:97 `this == cheese`}`（端口 id = {@code mite:cheese}，`MiteFoods:41` 注册）。 */
	private static boolean isCheese(ItemStack stack) {
		return stack.is(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("mite", "cheese")));
	}
}
