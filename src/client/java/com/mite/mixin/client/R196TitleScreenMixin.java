package com.mite.mixin.client;

import com.mite.client.MiteTitleArt;
import com.mite.client.MiteTitleEffects;
import com.mite.client.MiteTitleSplash;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O-234 / F1-RS-001 + O-242/O-245: replace the 26.3 title-screen art (modern logo crop + modern splash) with the R196
 * {@code blt} main menu art while keeping the vanilla widget/button layout and behaviour untouched, and add the two
 * R196 title-screen extras: the bullet-hole mini game ({@code blt.java:495-547}) and the splash link dialog
 * ({@code blt.java:708-731} → {@code bcx}).
 *
 * <p>Redirect targets are exactly the two calls in {@code TitleScreen.extractRenderState}:
 * {@code this.logoRenderer.extractRenderState(graphics, this.width, ...)} and
 * {@code this.splash.extractRenderState(graphics, this.width, this.font, widgetFade)}.
 */
@Mixin(TitleScreen.class)
public abstract class R196TitleScreenMixin {
	/** canonical {@code blt.java:50} {@code private float c = b.nextFloat()} — rolled once per title screen. */
	@Unique
	private float mite$logoCoin;
	@Unique
	private boolean mite$logoCoinRolled;
	/** canonical {@code blt} instance state (bullet holes + guten_tag animation machine). */
	@Unique
	private final MiteTitleEffects mite$effects = new MiteTitleEffects();
	/** the splash currently shown (needed by the link hit test, canonical {@code blt.enum_special_splash}). */
	@Shadow
	private SplashRenderer splash;

	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IF)V"))
	private void mite$r196Logo(LogoRenderer renderer, GuiGraphicsExtractor graphics, int screenWidth, float alpha) {
		if (!this.mite$logoCoinRolled) {
			this.mite$logoCoin = java.util.concurrent.ThreadLocalRandom.current().nextFloat();
			this.mite$logoCoinRolled = true;
		}
		MiteTitleArt.drawLogo(graphics, screenWidth, this.mite$logoCoin, alpha);
	}

	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/SplashRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/client/gui/Font;F)V"))
	private void mite$r196Splash(SplashRenderer renderer, GuiGraphicsExtractor graphics, int screenWidth, Font font, float alpha) {
		Component splashText = ((MiteSplashAccessor) renderer).mite$splash();

		if (splashText == null) {
			return;
		}

		// canonical blt.java:521/529: 弹孔位置用当前 GUI 尺寸（this.g/this.h）
		TitleScreen self = (TitleScreen) (Object) this;
		this.mite$effects.setScreenSize(self.width, self.height);
		MiteTitleArt.drawSplash(graphics, font, screenWidth, alpha, splashText, this.mite$effects);
	}

	/** canonical {@code blt.java:706}: {@code super.a(...); this.drawBulletHoles();} — 弹孔画在所有 widget 之上。 */
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mite$r196BulletHoles(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		this.mite$effects.drawBulletHoles(graphics);
	}

	/**
	 * canonical {@code blt.java:708-731}: 点到 splash 区域（x ∈ [(w+42)/2, (w+302)/2]、y ∈ [35,90]）且该 splash 有 URL 时
	 * 弹出链接确认框（R196 = 自绘 {@code bcx}，含美术大图）；端口用 26.3 的 {@code ConfirmLinkScreen}（打开/复制/取消），
	 * **登记偏差**：确认框内不含 R196 的 rp_videos/cogmind/ludwig 大图。
	 */
	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void mite$r196SplashLink(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		if (this.splash == null || event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
			return;
		}

		Component splashText = ((MiteSplashAccessor) this.splash).mite$splash();

		if (splashText == null) {
			return;
		}

		MiteTitleSplash special = MiteTitleSplash.byText(splashText.getString());

		if (special == null || special.url() == null) {
			return;
		}

		TitleScreen self = (TitleScreen) (Object) this;
		double x = event.x();
		double y = event.y();

		if (x >= (self.width + 42) / 2.0 && x <= (self.width + 302) / 2.0 && y >= 35.0 && y <= 90.0) {
			Minecraft minecraft = Minecraft.getInstance();
			ConfirmLinkScreen.confirmLinkNow(self, java.net.URI.create(special.url()), true);
			cir.setReturnValue(true);
		}
	}
}
