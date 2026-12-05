package com.mite.mixin.client;

import java.util.function.Supplier;

import com.mite.client.MiteAchievementsScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 暂停菜单「成就」入口（canonical {@code avy:22/74-78}：游戏内暂停菜单 id 5
 * {@code gui.achievements} → {@code new awq(this.f.y)}）——工单 #38。
 *
 * <p>26.3 的暂停菜单把该位置保留为现代 {@code ADVANCEMENTS} 按钮（{@code gui.advancements} →
 * {@code AdvancementsScreen}）。本 mixin 把 `openScreenButton(ADVANCEMENTS, ...)` 这一调用
 * （{@code createPauseMenu} 中第一个 {@code openScreenButton} 调用）重定向到 {@link MiteAchievementsScreen}，
 * 并用 R196 的 {@code gui.achievements}（"Achievements"）替换按钮文字。
 *
 * <p>其余（统计/选项/世界选项/断开）若被同一调用点覆盖则按原逻辑重建（等价于
 * {@code PauseScreen.openScreenButton} 的方法体）。
 */
@Mixin(PauseScreen.class)
public class PauseScreenAdvancementsMixin {
	@Redirect(method = "createPauseMenu", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/PauseScreen;openScreenButton(Lnet/minecraft/network/chat/Component;Ljava/util/function/Supplier;)Lnet/minecraft/client/gui/components/Button;",
			ordinal = 0))
	private Button mite$achievementsEntry(PauseScreen self, Component message, Supplier<Screen> newScreen) {
		if (message.getContents() instanceof TranslatableContents contents
				&& "gui.advancements".equals(contents.getKey())) {
			return Button.builder(Component.translatable("gui.achievements"),
					button -> Minecraft.getInstance().gui.setScreen(new MiteAchievementsScreen()))
					.width(98).build();
		}

		return Button.builder(message, button -> Minecraft.getInstance().gui.setScreen(newScreen.get()))
				.width(98).build();
	}
}
