package com.mite.mixin.client;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.contents.TranslatableContents;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-265 · RS-035：暂停菜单按 R196 版式对齐。
 *
 * <p><b>canonical 证据（{@code avy.java:10-37}，{@code var1 = -16}）</b>：
 * <pre>
 *   menu.returnToGame   200x20 @ (w/2-100, h/4+24-16 = h/4+8)
 *   gui.achievements     98x20 @ (w/2-100, h/4+48-16 = h/4+32)
 *   gui.stats            98x20 @ (w/2+2,   h/4+32)
 *   menu.options         98x20 @ (w/2-100, h/4+96-16 = h/4+80)
 *   menu.shareToLan      98x20 @ (w/2+2,   h/4+80)      (R196 有；26.3 无此按钮 ⇒ 不制造)
 *   menu.returnToMenu / menu.disconnect  200x20 @ (w/2-100, h/4+120-16 = h/4+104)
 * </pre>
 * 26.3 {@code PauseScreen.createPauseMenu} 为 204 宽 + 98 成对 + 四个 20x20 图标按钮（举报/反馈/好友/玩家举报）+ 世界选项；
 * R196 没有这些入口 ⇒ 本 mixin **按 R196 坐标摆放、把 R196 不存在的按钮隐藏**（图标按钮与 worldOptions）。
 *
 * <p>隐藏/摆放只动 widget 几何与可见性，不改任何按钮的行为（返回游戏/进度/统计/选项/退出仍走原回调）。
 */
@Mixin(PauseScreen.class)
public abstract class MitePauseLayoutMixin {
	@Inject(method = "init", at = @At("TAIL"))
	private void mite$r196PauseLayout(CallbackInfo ci) {
		Screen self = (Screen) (Object) this;
		int centerX = self.width / 2;
		int base = self.height / 4;

		for (var listener : self.children()) {
			if (!(listener instanceof AbstractWidget widget)) {
				continue;
			}

			String key = widget.getMessage().getContents() instanceof TranslatableContents translatable
					? translatable.getKey()
					: null;

			if (key == null) {
				// R196 has no such entry (icon buttons carry an empty label)
				if (widget instanceof Button) {
					widget.visible = false;
				}
				continue;
			}

			switch (key) {
				case "menu.returnToGame" -> place(widget, centerX - 100, base + 8, 200);
				case "gui.advancements", "gui.achievements" -> place(widget, centerX - 100, base + 32, 98);
				case "gui.stats" -> place(widget, centerX + 2, base + 32, 98);
				case "menu.options" -> place(widget, centerX - 100, base + 80, 98);
				// 2026-10-22 董事长指示：**恢复**「世界选项…」按钮（放在 R196 `menu.shareToLan` 的槽位，即「选项…」右侧）。
				case "options.worldOptions.button" -> place(widget, centerX + 2, base + 80, 98);
				case "menu.disconnect", "menu.saveAndQuit", "menu.returnToMenu" ->
						place(widget, centerX - 100, base + 104, 200);
				// the screen title (menu.game / menu.paused) is a StringWidget: leave it alone
				case "menu.game", "menu.paused" -> {
				}
				default -> {
					if (widget instanceof Button) {
						widget.visible = false; // links / reporting / feedback / friends: absent in R196
					}
				}
			}
		}
	}

	private static void place(AbstractWidget widget, int x, int y, int width) {
		widget.setRectangle(width, 20, x, y);
	}
}
