package com.mite.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * R196 main-menu (canonical {@code blt extends awe}, verified-src/blt.java) art layer for the 26.3 {@code TitleScreen}.
 *
 * <p>26.3 draws its own logo through {@code LogoRenderer} (a 256x64 crop of {@code textures/gui/title/minecraft.png})
 * and its splash through {@code SplashRenderer}; the R196 art cannot be reached that way (R196's logo texture is a
 * 256x256 sheet of five pieces, blt.java:545-560), so {@code R196TitleScreenMixin} redirects both calls into here.
 *
 * <p>Geometry is copied from canonical; the animated guten_tag state machine, the bullet-hole mini-game and the
 * splash-link confirm dialog are registered as follow-ups (see reviews/reports-20261019/F1-234-report.md).
 */
public final class MiteTitleArt {
	/** R196 {@code blt.java:38} {@code y = new bjo("textures/gui/title/minecraft.png")} (256x256 piece sheet). */
	private static final Identifier LOGO = id("textures/gui/title/minecraft.png");
	/** R196 {@code blt.java:37} {@code clickMeTexture}. */
	private static final Identifier CLICK_ME = id("textures/gui/title/click_me_angled.png");
	/** R196 {@code blt.java:39} {@code bulletHoleTexture} (288x250) — kept for the registered bullet-hole follow-up. */
	private static final Identifier BULLET_HOLE = id("textures/gui/title/bullet_hole.png");
	/** R196 {@code blt.java:40} {@code ice_cream = new bjo("textures/items/bowls/ice_cream.png")}. */
	private static final Identifier ICE_CREAM = id("textures/item/bowl_ice_cream.png");

	/** R196 {@code blt.java:50} {@code private float c} — 1-in-10000 two-piece logo draw. */
	public static final float LOGO_TWO_PIECE_THRESHOLD = 1.0E-4F;

	private MiteTitleArt() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("mite", path);
	}

	public static Identifier bulletHoleTexture() {
		return BULLET_HOLE;
	}

	/** canonical {@code blt.java:545-560}: logo at (width/2 - 137, 30), two variants chosen by {@code c}. */
	public static void drawLogo(GuiGraphicsExtractor graphics, int screenWidth, float coin, float alpha) {
		int x = screenWidth / 2 - 137;
		int y = 30;
		int color = ARGB.white(alpha);
		if (coin < LOGO_TWO_PIECE_THRESHOLD) {
			blitPart(graphics, x, y, 0, 0, 99, 44, color);
			blitPart(graphics, x + 99, y, 129, 0, 27, 44, color);
			blitPart(graphics, x + 99 + 26, y, 126, 0, 3, 44, color);
			blitPart(graphics, x + 99 + 26 + 3, y, 99, 0, 26, 44, color);
			blitPart(graphics, x + 155, y, 0, 45, 155, 44, color);
		} else {
			blitPart(graphics, x, y, 0, 0, 155, 44, color);
			blitPart(graphics, x + 155, y, 0, 45, 155, 44, color);
		}
	}

	/**
	 * canonical {@code blt.java:561-601}: splash at (width/2 + 90, 70), rotated -20 degrees, scale
	 * {@code (1.8 - |sin(ms%1000/1000*2pi)|*0.1) * 100/(textWidth+32)}, colour 0xFFFF00; mite_migos keeps the
	 * un-divided scale (x0.86206895) because its text is drawn empty.
	 */
	public static void drawSplash(GuiGraphicsExtractor graphics, Font font, int screenWidth, float alpha, Component splash,
			MiteTitleEffects effects) {
		String raw = splash.getString();
		MiteTitleSplash special = MiteTitleSplash.byText(raw);
		String modified = special == null ? raw : special.modifiedText(raw);
		// canonical blt.java:503-509: "Attackington's Aspect!" flips with the day of month parity.
		if (special == null && "Attackington's Aspect!".equals(raw)) {
			int day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH);
			modified = day % 2 == 0 ? raw : "Withstandington's Aspect!";
		}
		Component label = Component.literal(modified);
		int textWidth = font.width(label);
		float scale = 1.8F - Mth.abs(Mth.sin((float) (Util.getMillis() % 1000L) / 1000.0F * (float) (Math.PI * 2)) * 0.1F);
		if (special == MiteTitleSplash.MITE_MIGOS) {
			scale *= 0.86206895F;
		} else {
			scale = scale * 100.0F / (textWidth + 32);
		}
		int color = ARGB.color((int) (255.0F * alpha), 0xFFFF00);
		drawSplashText(graphics, font, screenWidth / 2.0F + 90.0F, scale, label, color, special, effects);
		// canonical blt.java:689-699: "Double whammy!" draws the same modified splash a second time, mirrored.
		if ("Double whammy!".equals(raw)) {
			drawSplashText(graphics, font, screenWidth / 2.0F - 90.0F, scale, label, color, null, null);
		}
	}

	private static void drawSplashText(GuiGraphicsExtractor graphics, Font font, float x, float scale, Component label,
			int color, MiteTitleSplash special, MiteTitleEffects effects) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, 70.0F);
		graphics.pose().rotate((float) Math.toRadians(-20.0));
		graphics.pose().scale(scale, scale);
		graphics.text(font, label, 0, -8, color, true);
		if (special != null) {
			drawSpecialArt(graphics, font, special, color, effects);
		}
		graphics.pose().popMatrix();
	}

	private static void drawSpecialArt(GuiGraphicsExtractor graphics, Font font, MiteTitleSplash special, int color,
			MiteTitleEffects effects) {
		switch (special) {
			case RONIN_PAWN -> {
				blitFull(graphics, special.art(), -14, -18, 28, 28);
				blitFull(graphics, CLICK_ME, -1, 7, 8, 8);
			}
			case MITE_MIGOS -> {
				blitFull(graphics, special.art(), -48, -18, 96, 24);
				blitFull(graphics, CLICK_ME, -8, 0, 8, 8);
			}
			case GUTEN_TAG -> {
				// canonical blt.java:632-676：7 帧动画 + 枪声 + 弹孔链（状态机在 MiteTitleEffects 内逐句照搬）
				if (effects != null) {
					effects.drawGutenTag(graphics, MiteTitleSplash.GUTEN_TAG_FRAMES);
				} else {
					blitFull(graphics, special.art(), -10, -16, 28, 28);
				}
			}
			case COGMIND, LUDWIG -> blitFull(graphics, CLICK_ME, -1, 0, 8, 8);
			case ICE_CREAM -> blitFull(graphics, ICE_CREAM, -3, -2, 20, 20);
			case ELITE_DANGEROUS -> {
				// canonical blt.java:606-613: two extra yellow strings at 0.5x / 0.25x inside the splash matrix.
				graphics.pose().scale(0.5F, 0.5F);
				graphics.text(font, Component.literal("It's a different kind of game"), 28, 4, color, true);
				graphics.pose().scale(0.5F, 0.5F);
				graphics.text(font, Component.literal("TM"), 204, 6, color, true);
			}
		}
	}

	/** 1:1 sub-rectangle of the 256x256 logo sheet. */
	private static void blitPart(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height, int color) {
		graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, LOGO, x, y, (float) u, (float) v,
				width, height, width, height, 256, 256, color);
	}

	/** Whole texture stretched into {@code width x height} — canonical {@code drawTexturedModalRect2(x, y, w, h)}. */
	private static void blitFull(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height) {
		graphics.blit(texture, x, y, x + width, y + height, 0.0F, 1.0F, 0.0F, 1.0F);
	}
}
