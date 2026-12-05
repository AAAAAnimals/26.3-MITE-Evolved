package com.mite.mixin;

import com.mite.content.MiteQuality;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 合成格修理（canonical {@code aaf.java:297-361 findMatchingRecipe} 的修理分支 + {@code aaf.java:285-295}）。
 *
 * <p>canonical 门（全部为硬门，任一不满足即“不是配方”）：</p>
 * <ol>
 *   <li>{@code :306-319} 合成格内**恰好两件**非空；</li>
 *   <li>{@code :321} 同物品、双方数量 1、且 {@code yc.g[id].isRepairable()}（可损伤物品）；</li>
 *   <li>{@code :322} 双方都必须**已受损**（{@code ye.i()} = {@code g() && damage != 0}，见 {@code ye.java:202-212}）；</li>
 *   <li>{@code :323-325} 品质必须相同（{@code null} 与 {@code null} 相同）；</li>
 *   <li>{@code :327} 双方都**未附魔**（{@code ye.y()} 见 {@code ye.java:881-883}）；附魔任一方 ⇒ 不是修理配方；</li>
 *   <li>{@code :328-336} 染色：一方染而另一方不染 ⇒ 不成立；双方都染则颜色必须一致；</li>
 *   <li>{@code :285-295} 结果耐久 = 双方剩余耐久之和（**封顶到上限，无百分比加成**）。</li>
 * </ol>
 *
 * <p>结果：{@code :345-354} 同物品 ×1、伤害取上式、染色从第一件复制、品质=输入品质
 * （{@code setQualityOverride(var4.getQuality())}）、难度=该物品最低制作难度/2、经验费用豁免、{@code setRepair()}。</p>
 *
 * <p>Player-dependent repair quality failure and XP exemption are applied by MiteCraftingGate.
 */
@Mixin(RepairItemRecipe.class)
public abstract class R196RepairItemRecipeMixin {
	@Inject(method = "matches", at = @At("HEAD"), cancellable = true)
	private void mite$r196RepairMatches(CraftingInput input, Level level, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(mite$combine(input) != null);
	}

	@Inject(method = "assemble", at = @At("HEAD"), cancellable = true)
	private void mite$r196RepairAssemble(CraftingInput input, CallbackInfoReturnable<ItemStack> cir) {
		ItemStack[] pair = mite$combine(input);

		if (pair == null) {
			cir.setReturnValue(ItemStack.EMPTY);
			return;
		}

		ItemStack first = pair[0];
		ItemStack second = pair[1];
		int maxDamage = first.getMaxDamage();
		int remaining = (maxDamage - first.getDamageValue()) + (maxDamage - second.getDamageValue());
		remaining = Math.min(remaining, maxDamage);
		ItemStack result = new ItemStack(first.getItem());
		result.setDamageValue(maxDamage - remaining);

		if (first.has(DataComponents.DYED_COLOR)) {
			result.set(DataComponents.DYED_COLOR, first.get(DataComponents.DYED_COLOR));
		}

		MiteQuality quality = MiteQuality.of(first);

		if (quality != null) {
			MiteQuality.set(result, quality);
		}

		cir.setReturnValue(result);
	}

	/** canonical {@code aaf.java:306-336}；返回 {@code [first, second]} 或 {@code null}。 */
	private static ItemStack[] mite$combine(CraftingInput input) {
		ItemStack first = null;
		ItemStack second = null;
		int filled = 0;

		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);

			if (!stack.isEmpty()) {
				if (filled == 0) {
					first = stack;
				} else if (filled == 1) {
					second = stack;
				}

				filled++;
			}
		}

		if (filled != 2 || first == null || second == null) {
			return null;
		}

		// :321 同物品 + 双方 1 个 + 可修理
		if (!first.is(second.getItem()) || first.getCount() != 1 || second.getCount() != 1
				|| !first.isDamageableItem()) {
			return null;
		}

		// :322 双方都已受损
		if (first.getDamageValue() == 0 || second.getDamageValue() == 0) {
			return null;
		}

		// :323-325 品质相同
		MiteQuality firstQuality = MiteQuality.of(first);
		MiteQuality secondQuality = MiteQuality.of(second);

		if (firstQuality != secondQuality) {
			return null;
		}

		// :327 双方未附魔
		if (!EnchantmentHelper.getEnchantmentsForCrafting(first).isEmpty()
				|| !EnchantmentHelper.getEnchantmentsForCrafting(second).isEmpty()) {
			return null;
		}

		// :328-336 染色一致性
		boolean firstDyed = first.has(DataComponents.DYED_COLOR);
		boolean secondDyed = second.has(DataComponents.DYED_COLOR);

		if (firstDyed != secondDyed) {
			return null;
		}

		if (firstDyed && !first.get(DataComponents.DYED_COLOR).equals(second.get(DataComponents.DYED_COLOR))) {
			return null;
		}

		return new ItemStack[] { first, second };
	}
}
