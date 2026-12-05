package com.mite.mixin.client;

import com.mite.content.MiteFurnaceContainers;
import com.mite.content.MiteFurnaceHeat;
import com.mite.content.MiteSmelting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** axs.a(mouse_x,mouse_y,float):38-64：被拒后按原顺序显示炉槽原因。 */
@Mixin(AbstractContainerScreen.class)
public class FurnaceRejectionScreenMixin {
	@Shadow @Final protected AbstractContainerMenu menu;
	@Shadow protected Slot hoveredSlot;
	@Unique private boolean mite$rejected;

	@Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"))
	private void mite$rememberRejected(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
		if (this.menu instanceof AbstractFurnaceMenu && slot != null && input == ContainerInput.PICKUP
				&& !this.menu.getCarried().isEmpty() && !slot.mayPlace(this.menu.getCarried())) {
			this.mite$rejected = true;
		}
	}

	@Inject(method = "extractTooltip", at = @At("TAIL"))
	private void mite$explainRejected(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		if (!this.mite$rejected || !(this.menu instanceof AbstractFurnaceMenu)) return;
		var stack = this.menu.getCarried();
		if (stack.isEmpty()) return;
		Slot slot = this.hoveredSlot;
		if (slot == null) {
			this.mite$rejected = false;
			return;
		}
		var block = MiteFurnaceContainers.block(slot.container);
		int maximum = MiteFurnaceHeat.furnaceMaxHeat(block);
		if (maximum <= 0 || slot.mayPlace(stack)) return;
		String reason = null;
		if (com.mite.content.MiteFurnaceItems.rejectsLargeItem(block, stack)) reason = "wontFit";
		else if (slot.index == 0 && !MiteSmelting.hasRecipe(stack)) reason = "cantSmelt";
		else if (slot.index == 1) {
			int heat = MiteFurnaceHeat.fuelHeat(stack);
			if (heat < 1) reason = "notFuel";
			else if (heat > maximum) reason = "tooHot";
		}
		if (reason != null) graphics.setTooltipForNextFrame(
				Component.translatable("container.furnace." + reason).withStyle(ChatFormatting.RED), mouseX, mouseY);
	}
}
