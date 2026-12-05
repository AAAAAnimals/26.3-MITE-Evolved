package com.mite.mixin.client;

import com.mite.client.MiteXpBar;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.contextualbar.ContextualBar;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * #1(a5) XP 条 / 跳跃条的**唯一所有者**（统筹硬要求，canonical {@code avj:161-208}）。
 *
 * <p>把 {@code Hud.extractHotbarAndDecorations}（{@code Hud.java:558-563}）的 modern contextual 条三处调用整体替换：
 * <ol>
 *   <li>{@code ContextualBar.extractBackground} ⇒ {@link MiteXpBar} 的 R196 经验/跳跃条；</li>
 *   <li>{@code ContextualBar.extractExperienceLevel} ⇒ 取消（R196 自画等级文字：色/位置/描边不同）；</li>
 *   <li>{@code ContextualBar.extractRenderState} ⇒ 取消（ExperienceBar/JumpableVehicleBar 该方法为空，
 *       locator 等其它 contextual 类型在 R196 条中不存在，接管期间不再补画）。</li>
 * </ol>
 * 快捷栏（{@code extractItemHotbar}）与手持名（{@code extractSelectedItemName}）保留。
 */
@Mixin(Hud.class)
public class R196XpBarMixin {
	@Redirect(method = "extractHotbarAndDecorations",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"))
	private void mite$r196XpOrJumpBar(ContextualBar bar, GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		MiteXpBar.extract(graphics);
	}

	@Redirect(method = "extractHotbarAndDecorations",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractExperienceLevel(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"))
	private void mite$suppressModernExperienceLevel(GuiGraphicsExtractor graphics, Font font, int experienceLevel) {
		// R196 自画等级文字；现代版本还会在负等级/颜色/描边上重复画一遍。
	}

	@Redirect(method = "extractHotbarAndDecorations",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"))
	private void mite$suppressModernContextualForeground(ContextualBar bar, GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		// locator 等现代 contextual 条不在 R196 中；接管期间不再由原链补画。
	}
}
