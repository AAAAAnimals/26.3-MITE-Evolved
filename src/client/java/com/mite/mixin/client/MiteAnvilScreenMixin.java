package com.mite.mixin.client;

import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.world.inventory.AnvilMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 铁砧（{@code va}）**无费用显示**：现代 {@code AnvilScreen.extractLabels:95-117} 显示
 * {@code container.repair.cost = menu.getCost()}（等级费用）。R196 铁砧不消耗经验（见 {@code MiteAnvilMenuMixin}），
 * 故把客户端读到的 cost 置 0（{@code cost > 0} 分支不进入 → 不显示）。
 */
@Mixin(AnvilScreen.class)
public abstract class MiteAnvilScreenMixin extends net.minecraft.client.gui.screens.inventory.ItemCombinerScreen<AnvilMenu> {
	protected MiteAnvilScreenMixin(AnvilMenu menu, net.minecraft.world.entity.player.Inventory inventory,
			net.minecraft.network.chat.Component title, net.minecraft.resources.Identifier texture) {
		super(menu, inventory, title, texture);
	}

	/** awy:231-239: append an empty line and gold warning only for the result slot. */
	@Override
	protected java.util.List<net.minecraft.network.chat.Component> getTooltipFromContainerItem(net.minecraft.world.item.ItemStack stack) {
		var lines = new java.util.ArrayList<>(super.getTooltipFromContainerItem(stack));
		if (this.hoveredSlot != null && this.hoveredSlot.index == this.menu.getResultSlot()) {
			int fail = this.menu.getCost();
			if (fail == 1 || fail == 2) {
				lines.add(net.minecraft.network.chat.Component.empty());
				lines.add(net.minecraft.network.chat.Component.translatable(fail == 1
						? "container.repair.insufficientSkill" : "container.repair.needsHarderAnvil")
						.withStyle(net.minecraft.ChatFormatting.GOLD));
			}
		}
		return lines;
	}
	@Redirect(method = "extractLabels", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/AnvilMenu;getCost()I"))
	private int mite$noCostDisplay(AnvilMenu menu) {
		return 0;
	}

	/**
	 * canonical R196 铁砧改名输入上限 = <b>40 字符</b>（1.6.4 {@code GuiRepair} 的
	 * {@code textField.setMaxStringLength(40)}）；现代 {@code AnvilScreen} 是 50。
	 */
	@Redirect(method = "subInit", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/EditBox;setMaxLength(I)V"))
	private void mite$nameLimit40(net.minecraft.client.gui.components.EditBox editBox, int original) {
		editBox.setMaxLength(40);
	}

	@Redirect(method = {"subInit", "extractBackground"}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/Slot;hasItem()Z"))
	private boolean mite$renamableField(net.minecraft.world.inventory.Slot slot) {
		return slot.hasItem() && com.mite.content.MiteRenamable.isRenamable(slot.getItem());
	}

	@Redirect(method = "slotChanged", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/EditBox;setEditable(Z)V"))
	private void mite$renamableChanged(net.minecraft.client.gui.components.EditBox box, boolean nonempty,
			net.minecraft.world.inventory.AbstractContainerMenu menu, int slotIndex, net.minecraft.world.item.ItemStack stack) {
		box.setEditable(nonempty && com.mite.content.MiteRenamable.isRenamable(stack));
	}
}
