package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class R196ContainerSneakMixin {
	@Shadow @Final private Minecraft minecraft;
	@Shadow private Screen screen;

	@Inject(method = "setScreen", at = @At("HEAD"))
	private void mite$rememberContainer(Screen next, CallbackInfo ci,
			@Share("mite$leftContainer") LocalBooleanRef leftContainer) {
		leftContainer.set(next == null && this.screen instanceof AbstractContainerScreen<?>);
	}

	@WrapOperation(method = "setScreen", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/MouseHandler;grabMouse()V"))
	private void mite$clearHeldSneak(MouseHandler mouse, Operation<Void> original,
			@Share("mite$leftContainer") LocalBooleanRef leftContainer) {
		original.call(mouse);
		// atv:536-571,1002-1017: returning from a screen does not synthesize a new key press.
		if (leftContainer.get() && !this.minecraft.options.toggleCrouch().get()) {
			this.minecraft.options.keyShift.setDown(false);
		}
	}
}
