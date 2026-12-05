package com.mite.mixin.client;

import com.mite.client.R196StatsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 把宿主 26.3 {@link StatsScreen}（通用/物品/生物 Tab）整体替换成 R196 {@code awr} GuiStats 的移植
 * {@link R196StatsScreen}（通用/方块/物品 三按钮）。仅替换“恰好是 StatsScreen 类”的实例，子类（含本移植）原样放行。
 */
@Mixin(Gui.class)
public abstract class R196StatsScreenSwapMixin {
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true, require = 1)
	private Screen mite$swapR196StatsScreen(Screen screen) {
		if (screen != null && screen.getClass() == StatsScreen.class) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) {
				return new R196StatsScreen(((R196StatsScreenAccessor) screen).mite$getLastScreen(), mc.player.getStats());
			}
		}
		return screen;
	}
}
