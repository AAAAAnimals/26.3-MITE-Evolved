package com.mite.mixin.client;

import com.mite.content.MiteAutoFishingPayload;
import com.mite.content.MiteAutoFishingPolicy;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.item.FishingRodItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MiteAutoFishingMouseMixin {
	@Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
	private void mite$toggleAutoFishing(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || window == 0L || window != client.getWindow().handle()
				|| !((MouseHandler) (Object) this).isMouseGrabbed()) return;
		boolean hasRod = client.player.getMainHandItem().getItem() instanceof FishingRodItem
				|| client.player.getOffhandItem().getItem() instanceof FishingRodItem;
		boolean guiOpen = client.gui.screen() != null || client.gui.overlay() != null;
		if (!MiteAutoFishingPolicy.shouldInterceptToggle(button.button() == InputConstants.MOUSE_BUTTON_RIGHT,
				action == InputConstants.PRESS, button.hasControlDown(), hasRod, guiOpen)
				|| !ClientPlayNetworking.canSend(MiteAutoFishingPayload.TYPE)) return;

		ClientPlayNetworking.send(new MiteAutoFishingPayload());
		ci.cancel();
	}
}
