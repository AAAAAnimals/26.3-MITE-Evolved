package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.client.MiteHudMode;

import net.minecraft.client.renderer.GameRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 F1 三态的第二层：{@code gui_mode != 2} 时仍绘制第一人称手持物与叠层（{@code bfe:509-513}）
 * 以及受伤/诅咒暗角（{@code avj:61-65}）。
 *
 * <p>现代用单一 {@code GuiRenderState.isHudHidden} 同时压掉 HUD、手持物（{@code GameRenderer.renderItemInHand:380}）
 * 与叠层提交（{@code GameRenderer.render3dHud:695}）。本 mixin 把这两处读数改成
 * 「HUD 隐藏 **且** 第三态」，从而让 mode 1 保留手持物/叠层，mode 2 才全部隐藏。
 *
 * <p>{@code render3dHud} 里还有一处 {@code isHudHidden}（:715，3D 调试准星）——R196 准星属于 HUD 且
 * 只在 {@code gui_mode == 0} 绘制（{@code avj:113}），故**不动**它（惰性：两处读数用 ordinal 区分，只改第 0 处）。
 */
@Mixin(GameRenderer.class)
public class R196HudModeGameRendererMixin {
	@ModifyExpressionValue(
		method = "renderItemInHand",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/gui/GuiRenderState;isHudHidden:Z", opcode = 180)
	)
	private boolean mite$handVisibleOnModeOne(boolean original) {
		return original && MiteHudMode.hideHandsAndVignette();
	}

	@ModifyExpressionValue(
		method = "render3dHud",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/gui/GuiRenderState;isHudHidden:Z", opcode = 180, ordinal = 0)
	)
	private boolean mite$overlayVisibleOnModeOne(boolean original) {
		return original && MiteHudMode.hideHandsAndVignette();
	}
}
