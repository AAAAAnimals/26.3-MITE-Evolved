package com.mite.mixin;

import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.util.Prediction;

/**
 * 合成结果容器物落点（SF-0036）。
 *
 * <p>canonical {@code wd.java:104-135}（ResultSlot.onTake 覆写）：结果栈先进背包
 * （{@code :108 addItemStackToInventoryOrDropIt}），随后逐格消耗；容器物
 * {@code var5 = new ye(var4.b().t())} 的落点是：先试 {@code this.b.bn.a(var5)}
 * （背包能否放下），**放得下就不再回输入格**；放不下且该格已空才写回；否则
 * {@code this.b.b(var5)}（丢弃）。
 *
 * <p>现代 {@code ResultSlot.onTake}（reference/mc-26.3-src/net/minecraft/world/inventory/
 * ResultSlot.java:108-116）先判 {@code itemStack.isEmpty()} 就直接
 * {@code craftSlots.setItem(slot, replacement)}，只在「格里有剩余物且不是同类」时才走
 * {@code player.getInventory().add(...)}。即原版**优先回写输入格**，与 R196 相反。
 *
 * <p>做法：重定向 onTake 内的两次 {@code CraftingContainer.setItem}，改为「先背包、
 * 再空格、最后丢弃」。
 */
@Mixin(ResultSlot.class)
public abstract class R196ResultSlotMixin {
	/** wd:124: an output of the container item's exact canonical class consumes that container. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "onTake", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/ResultSlot;getRemainingItems(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Lnet/minecraft/core/NonNullList;"))
	private net.minecraft.core.NonNullList<ItemStack> mite$suppressSameClassRemainders(ResultSlot slot,
			net.minecraft.world.item.crafting.CraftingInput input, net.minecraft.world.level.Level level,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.minecraft.core.NonNullList<ItemStack>> original,
			@Local(argsOnly = true) ItemStack output) {
		net.minecraft.core.NonNullList<ItemStack> remaining = original.call(slot, input, level);
		net.minecraft.core.NonNullList<ItemStack> filtered = null;
		for (int i = 0; i < remaining.size(); ++i) {
			if (com.mite.content.MiteW10CraftingTake.sameContainerClass(remaining.get(i), output)) {
				if (filtered == null) {
					filtered = net.minecraft.core.NonNullList.create();
					filtered.addAll(remaining);
				}
				filtered.set(i, ItemStack.EMPTY);
			}
		}
		return filtered == null ? remaining : filtered;
	}

	/** wd:120-132: consume the slot, then return a workbench's component only in the no-container branch. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "onTake", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/CraftingContainer;removeItem(II)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack mite$returnWorkbenchComponent(CraftingContainer craftSlots, int slot, int count,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<ItemStack> original,
			@Local(argsOnly = true) Player player) {
		ItemStack input = craftSlots.getItem(slot);
		ItemStack component = input.isEmpty() || input.getItem().getCraftingRemainder() != null
				? ItemStack.EMPTY : com.mite.content.MiteToolTable.getBlockComponent(input);
		ItemStack removed = original.call(craftSlots, slot, count);
		if (!player.level().isClientSide() && !removed.isEmpty() && !component.isEmpty()) {
			// ud:449-457: inventory first, then drop; this branch never refills the input slot.
			if (!player.getInventory().add(component)) player.drop(component, false, Prediction.PREDICTED);
		}
		return removed;
	}

	@Redirect(
		method = "onTake",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/CraftingContainer;setItem(ILnet/minecraft/world/item/ItemStack;)V")
	)
	private void mite$preferInventoryOverSlot(CraftingContainer craftSlots, int slot, ItemStack stack,
			@Local(argsOnly = true) Player player) {
		if (stack == null || stack.isEmpty()) {
			return;
		}

		// canonical wd.java:124：先试背包（放得下则容器物直接进背包，不回输入格）。
		if (player.getInventory().add(stack)) {
			return;
		}

		// canonical wd.java:125-126：背包满 → 该格已空才写回。
		if (craftSlots.getItem(slot).isEmpty()) {
			craftSlots.setItem(slot, stack);
			return;
		}

		// canonical wd.java:127-129：否则丢弃。
		player.drop(stack, false, Prediction.PREDICTED);
	}
}
