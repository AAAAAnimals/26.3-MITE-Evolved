package com.mite.mixin.client;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-266：R196 **写作屏**（canonical {@code axf}）几何对齐 —— **只改版式，不动编辑逻辑**。
 *
 * <p>可行依据：26.3 的文本编辑已被抽成可复用控件 {@link MultiLineEditBox}（自带光标/换行/鼠标落点/行数上限），
 * 屏类只负责几何；其私有 {@code backgroundTop()} 是面板纵向位置的唯一来源（4 个调用点）。
 *
 * <p><b>逐项对照（R196 {@code axf} ⇒ 端口）</b>
 * <ul>
 *   <li>面板 y：R196 固定 **10**（`axf:287` `var5=10`）⇒ {@code @Redirect backgroundTop()} 返回 10（面板/页指示/按钮位置一起走）</li>
 *   <li>页文本：R196 (panelLeft+36, **42**)，宽 **116**、14 行（128/9）⇒ 编辑框 `setRectangle(116,128,left+36,42)`</li>
 *   <li>翻页按钮：R196 23x13 @ (left+38, **164**)/(left+120, **164**)（`axf:73-74`）⇒ 由 init 原位重排</li>
 *   <li>Sign / Done：R196 **89x20** @ (center-91, **196**) / (center+2, 196)（`axf:63-64`）⇒ 原位重排 + 宽度 89</li>
 * </ul>
 *
 * <p><b>登记</b>：① 光标外观：1.6.4 是文本末尾 "_" 字符、现代是 caret（外观差，行为同）；② 折行宽度取 R196 的 116；
 * ③ 鼠标落点/翻页/保存行为由控件内部维持，需一次实机确认（D-0107：现在不测）。
 */
@Mixin(BookEditScreen.class)
public abstract class MiteBookEditLayoutMixin {
	@Redirect(method = {"init", "visitText", "extractBackground", "menuControlsTop"},
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/client/gui/screens/inventory/BookEditScreen;backgroundTop()I"))
	private int mite$r196BookTop(BookEditScreen self) {
		// canonical axf:287 -- fixed y=10
		return 10;
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void mite$r196BookEditLayout(CallbackInfo ci) {
		Screen self = (Screen) (Object) this;
		int left = (self.width - 192) / 2;
		int centerX = self.width / 2;

		for (var listener : self.children()) {
			if (!(listener instanceof AbstractWidget widget)) {
				continue;
			}

			if (widget instanceof MultiLineEditBox box) {
				// canonical axf:326-329 -- text origin (left+36, TOP+32), 116 wide, 14 lines
				box.setRectangle(116, 128, left + 36, 42);
				continue;
			}

			if (!(widget instanceof Button)) {
				continue;
			}

			int x = widget.getX();
			int y = widget.getY();

			// page arrows: init placed them at (left+43, top+157) and (left+116, top+157) with the original top=2
			if (y == 159 && x == left + 43) {
				widget.setRectangle(23, 13, left + 38, 164); // canonical axf:74 (prev)
			} else if (y == 159 && x == left + 116) {
				widget.setRectangle(23, 13, left + 120, 164); // canonical axf:73 (next)
			} else if (x == centerX - 100) {
				widget.setRectangle(89, 20, centerX - 91, 196); // canonical axf:63 (sign)
			} else if (x == centerX + 2) {
				widget.setRectangle(89, 20, centerX + 2, 196); // canonical axf:64 (done)
			}
		}
	}
}
