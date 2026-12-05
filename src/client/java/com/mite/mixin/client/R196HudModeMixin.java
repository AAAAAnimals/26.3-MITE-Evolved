package com.mite.mixin.client;

import com.mite.client.MiteHudMode;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 F1 三态（canonical {@code atv:1554-1557}）。
 *
 * <p>现代把 F1 做成布尔 {@code Hud.isHidden}（{@code Hud.toggle:206-208}，{@code Gui:340} 消费点击）：
 * 只有「全显示 / 全隐藏」两态。R196 是 {@code gui_mode} 0/1/2 三态，第三态额外隐藏第一人称手持物
 * （{@code bfe:509}）与受伤/诅咒暗角（{@code avj:61}）。
 *
 * <p>本 mixin 接管 {@code Hud.toggle}：按三态循环并保持 {@code isHidden = (gui_mode != 0)}，
 * 使 HUD/聊天/准星/手持名与 R196 的 {@code == 0} 门一致；mode 1 额外补画暗角（R196 在 mode 1 仍绘制，
 * 现代暗角在 {@code Hud.extractRenderState} 内，HUD 隐藏时不会执行）。手持物的补偿见
 * {@code R196HudModeGameRendererMixin}。
 */
@Mixin(Hud.class)
public abstract class R196HudModeMixin {
	@Shadow
	private boolean isHidden;

	@Shadow
	private Minecraft minecraft;

	@Shadow
	private void extractVignette(GuiGraphicsExtractor graphics, Entity camera) {
		throw new AssertionError();
	}

	// avj:113-137: ordinary crosshair is not restricted to first-person view.
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "extractCrosshair",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"))
	private boolean mite$crosshairInEveryView(boolean firstPerson) {
		return true;
	}

	// avj:120-137 draws the hotbar and crosshair without a cooldown or ready indicator.
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = {"extractCrosshair", "extractItemHotbar"},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
	private Object mite$hideModernAttackIndicator(Object selection) {
		return selection instanceof net.minecraft.client.AttackIndicatorStatus
				? net.minecraft.client.AttackIndicatorStatus.OFF : selection;
	}

	@Inject(method = "toggle", at = @At("HEAD"), cancellable = true)
	private void mite$cycleGuiMode(CallbackInfo ci) {
		MiteHudMode.cycle();
		this.isHidden = MiteHudMode.hudHidden();
		ci.cancel();
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mite$vignetteOnModeOne(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
		if (MiteHudMode.mode() == 1 && this.minecraft.level != null) {
			this.extractVignette(graphics, this.minecraft.getCameraEntity());
		}
	}
}
