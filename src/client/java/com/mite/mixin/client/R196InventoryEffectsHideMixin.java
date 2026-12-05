package com.mite.mixin.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** J1-09: R196 axp draws potion effects in the left status column (R196StatusBoxesMixin); hide host right column. */
@Mixin(EffectsInInventory.class)
public abstract class R196InventoryEffectsHideMixin {
	@Shadow @Final private AbstractContainerScreen<?> screen;

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void mite$hideHostEffects(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		if (this.screen instanceof InventoryScreen) {
			ci.cancel();
		}
	}
}