package com.mite.mixin.client;

import com.mite.client.MiteAchievementsScreen;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Gui.class)
public abstract class R196AdvancementKeyMixin {
	@Redirect(method = "handleKeybinds", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Gui;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V", ordinal = 0), require = 1)
	private void mite$openMiteAchievementsFromKeybind(Gui self, Screen screen) {
		self.setScreen(screen instanceof AdvancementsScreen ? new MiteAchievementsScreen() : screen);
	}
}
