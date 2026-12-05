package com.mite.mixin.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookSignScreen;
import net.minecraft.network.chat.Component;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * O-266 + O-275：R196 **签署屏**（canonical {@code axf} 的 signing 分支）几何对齐 —— 只改版式。
 *
 * <p><b>逐项对照（R196 {@code axf:290-310}，{@code var5=10} ⇒ 端口 {@code BookSignScreen}）</b>
 * <ul>
 *   <li>面板 y：R196 **10** ⇒ 26.3 {@code extractBackground} 的 blit y=2 改 10</li>
 *   <li><b>三个居中标签</b>（O-275）：R196 一律 {@code x = var4 + 36 + (116 - 文本宽) / 2}，
 *       y = {@code var5+32 / var5+48 / var5+58} = **42 / 58 / 68**（{@code axf:301 / 303 / 306}）：
 *       ① {@code book.editTitle} ② 书名 ③ {@code book.byAuthor}+作者。
 *       26.3 三者：① ② 由 `graphics.text` 自绘（原为 `+36+(114-w)/2`，宽度差 **2px** ⇒ 本轮按 canonical 公式改为 **116**）、
 *       ③ 书名由 {@link EditBox} 承载（原**左对齐** ⇒ 本轮 {@code setCentered(true)} + {@code setWidth(116)}：
 *       EditBox 的居中数学 {@code EditBox.java:492} = {@code getX() + (getWidth()-w)/2}，其 getX()=(w-114)/2-3=(w-192)/2+36
 *       ⇒ 与 canonical **逐式相同**）。</li>
 *   <li>{@code book.finalizeWarning}：R196 (36, **90**) 宽 **116**（{@code axf:308}，**左对齐**，不居中）⇒ 端口 y 82→90、宽 114→116</li>
 *   <li>Finalize / Cancel：R196 **89x20** @ (center-91, **196**) / (center+2, 196)（{@code axf:65-66}）⇒ 26.3 98x20
 *       @ (w/2-100, 196) / (w/2+2, 196) ⇒ 原位重排 + 宽度 89</li>
 * </ul>
 *
 * <p><b>不在本单</b>：1.6.4 把 {@code "_"} 当闪烁光标字符画（{@code axf:292-296 / 318-323}），现代是控件自绘 caret ⇒
 * 属控件级外观差，等董事长定（O-275 明确排除）。
 */
@Mixin(BookSignScreen.class)
public abstract class MiteBookSignLayoutMixin {
	/** 面板 y: 2 -> 10（canonical axf:287）。 */
	@ModifyArg(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"),
			index = 3)
	private int mite$r196SignPanelY(int y) {
		return 10;
	}

	/**
	 * {@code book.editTitle}：canonical {@code axf:301} —— {@code x = 面板左 + 36 + (116 - 文本宽)/2}、{@code y = 42}。
	 * （26.3 原文案为 {@code xo+36+(114-w)/2, 34}，宽度差 2px、y 差 8px。）
	 */
	@ModifyArgs(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V",
			ordinal = 0))
	private void mite$r196EditTitleLabel(Args args) {
		Font font = args.get(0);
		Component text = args.get(1);
		int panelLeft = (((Screen) (Object) this).width - 192) / 2;
		args.set(2, panelLeft + 36 + (116 - font.width(text)) / 2); // canonical axf:301
		args.set(3, 42);
	}

	/** {@code book.byAuthor}+作者：canonical {@code axf:306} —— 同公式、{@code y = 68}。 */
	@ModifyArgs(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V",
			ordinal = 1))
	private void mite$r196ByAuthorLabel(Args args) {
		Font font = args.get(0);
		Component text = args.get(1);
		int panelLeft = (((Screen) (Object) this).width - 192) / 2;
		args.set(2, panelLeft + 36 + (116 - font.width(text)) / 2); // canonical axf:306
		args.set(3, 68);
	}

	/** finalizeWarning y: 82 -> 90（canonical axf:308；左对齐不变）。 */
	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithWordWrap(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/FormattedText;IIIIZ)I"),
			index = 3)
	private int mite$r196WarningY(int y) {
		return 90;
	}

	/** finalizeWarning width: 114 -> 116（canonical axf:308 宽 116）。 */
	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithWordWrap(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/FormattedText;IIIIZ)I"),
			index = 4)
	private int mite$r196WarningWidth(int width) {
		return 116;
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void mite$r196SignLayout(CallbackInfo ci) {
		Screen self = (Screen) (Object) this;
		int centerX = self.width / 2;

		for (var listener : self.children()) {
			if (!(listener instanceof AbstractWidget widget)) {
				continue;
			}

			if (widget instanceof EditBox box) {
				// O-275: canonical axf:303 -- the title reads as centred text at y=58 within the 116-wide area,
				// no field border. EditBox.setCentered(true) gives getX() + (getWidth()-w)/2 (EditBox.java:492),
				// which with getWidth()=116 equals canonical exactly.
				box.setY(58);
				box.setBordered(false);
				box.setWidth(116);
				box.setCentered(true);
				continue;
			}

			if (!(widget instanceof Button)) {
				continue;
			}

			int x = widget.getX();

			if (x == centerX - 100) {
				widget.setRectangle(89, 20, centerX - 91, 196); // canonical axf:65 (finalize)
			} else if (x == centerX + 2) {
				widget.setRectangle(89, 20, centerX + 2, 196); // canonical axf:66 (cancel)
			}
		}
	}
}
