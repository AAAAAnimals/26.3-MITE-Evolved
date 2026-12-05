package com.mite.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.mite.content.MiteSkillDiagnostics;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** atv:1504-1518,1587-1588: clear in the ordinary pressed-key branch after debug/ESC handling. */
@Mixin(KeyboardHandler.class)
public abstract class W07SkillErrorKeyMixin {
	@Inject(method = "keyPress(JILnet/minecraft/client/input/KeyEvent;)V",
			at = @At(value = "INVOKE", target =
					"Lnet/minecraft/client/Minecraft;getDebugOverlay()Lnet/minecraft/client/gui/components/DebugScreenOverlay;"))
	private void mite$clearDiagnosticOnKeyEvent(long handle, int action, KeyEvent event,
			CallbackInfo ci, @Local Screen originalScreen) {
		// This point is reached only after the global-key/screen handlers and only for a down event.
		// Use the original local: ESC may have opened a menu earlier in this same branch.
		if (originalScreen == null && event.key() != InputConstants.KEY_F11
				&& InputConstants.isKeyDown(InputConstants.KEY_C)) {
			MiteSkillDiagnostics.clearErrorMessage();
		}
	}
}
