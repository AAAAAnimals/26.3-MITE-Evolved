package com.mite.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 工单 #40 派发「主副手（offhand）禁用」·**数据面**：R196 无副手槽 ⇒ 端口槽 40（{@code Inventory.SLOT_OFFHAND}）
 * **永不被写入**。
 *
 * <p>现代 {@code Inventory.setItem(slot, stack)}（{@code :382-391}）对 {@code slot == 40} 会写入
 * {@code equipment(OFFHAND)} ⇒ 本 mixin 在该槽直接取消写入。**登记（重要，2026-10-14 统筹复核纠正）**：
 * `setItemSlot(OFFHAND)` **不**经 `Inventory.setItem`（`LivingEntity:2277-2279` 直接 `equipment.set`），
 * 故本 mixin **不是**副手装备的充分门——真实门见
 * {@link R196NoOffhandEquipmentMixin}（`setItemSlot` 玩家专用）与
 * {@link R196NoOffhandEquipmentLoadMixin}（NBT 载入兜底）。本 mixin 仅兜「按 Inventory 索引 40 写入」这一支。
 */
@Mixin(Inventory.class)
public abstract class R196NoOffhandInventoryMixin {
	@Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoOffhandWrite(int slot, ItemStack itemStack, CallbackInfo ci) {
		if (slot == Inventory.SLOT_OFFHAND) {
			ci.cancel();
		}
	}

	@Inject(method = "getSlotWithRemainingSpace", at = @At("HEAD"), cancellable = true)
	private void mite$r196MainInventoryMergeOrder(ItemStack itemStack, CallbackInfoReturnable<Integer> cir) {
		// R196 ud.d scans only a[0..35] in natural order; selected and offhand slots are not special.
		for (int slot = 0; slot < 36; slot++) {
			if (this.mite$r196HasRemainingSpace(slot, itemStack)) {
				cir.setReturnValue(slot);
				return;
			}
		}
		cir.setReturnValue(-1);
	}

	private boolean mite$r196HasRemainingSpace(int slot, ItemStack itemStack) {
		ItemStack existing = ((Inventory) (Object) this).getItem(slot);
		return !existing.isEmpty()
				&& ItemStack.isSameItemSameComponents(existing, itemStack)
				&& existing.isStackable()
				&& existing.getCount() < existing.getMaxStackSize();
	}
}
