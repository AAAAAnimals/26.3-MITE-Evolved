package com.mite.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.BookSignScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * R196 经验条 / 跳跃条的**唯一绘制者**（canonical {@code avj.a(int,int):161-208}）。
 *
 * <p>由 {@link com.mite.mixin.client.R196XpBarMixin} 接管 {@code Hud.extractHotbarAndDecorations}
 * 的现代 contextual 条三处调用（背景 / 等级文字 / 前景），落实统筹「XP·跳跃唯一所有者」硬要求：
 * 现代 {@code ExperienceBar} / {@code JumpableVehicleBar} 的背景、{@code ContextualBar.extractExperienceLevel}
 * 与 locator 等其它 contextual 类型在接管期间**一律不再补画**。
 *
 * <p>互斥门（canonical {@code avj:164/177}）：
 * <ul>
 *   <li>骑乘可跳载具（{@code bex.u()} = 坐骑 instanceof {@code rs}）⇒ **跳跃条**；</li>
 *   <li>否则生存模式（R196 normal 下 {@code bdc.f()} = {@code ace.e()} 恒真；
 *       现代等价 = {@code gameMode.hasExperience()}）⇒ **经验条 + 非零等级文字**。</li>
 * </ul>
 * {@code gui_mode == 0} 由现代 {@code Hud.extractRenderState} 的 {@code !isHidden} 门承担；
 * canonical {@code !(screen instanceof axf)}（书籍界面）对应现代三个书籍界面。
 */
public final class MiteXpBar {
	/** R196 {@code avk.m} = {@code textures/gui/icons.png}（逐字节原包副本，mite 命名空间）。 */
	private static final Identifier ICONS = MiteSurvivalHud.ICONS;

	private static final int TEXTURE_SIZE = 256;
	private static final int BAR_WIDTH = 182;
	private static final int BAR_HEIGHT = 5;

	/** canonical {@code avj:192/194}：正等级 8453920、负等级 16716563。 */
	/**
	 * canonical {@code avj:193} {@code 8453920}（= 0x80FF20 绿色）。
	 *
	 * <p><b>2026-10-16 修复（C 夜窗 r1 实测：等级数字不可见）</b>：1.6.4 的 {@code fontRenderer} 颜色参数是
	 * **RGB（不透明黑 = 0）**，而同值在现代是 **ARGB**（{@code 0x0080FF20} ⇒ **alpha=0 ⇒ 全透明**）。
	 * ⇒ 现代必须补 {@code 0xFF000000}（= {@code 8453920 | 0xFF000000}）。
	 */
	private static final int LEVEL_TEXT_COLOR = 0xFF80FF20;

	/** canonical {@code avj:195} {@code 16716563}（= 0xFF1313 红色）⇒ 现代补 alpha = {@code 0xFFFF1313}。 */
	private static final int LEVEL_TEXT_COLOR_NEGATIVE = 0xFFFF1313;

	/** canonical {@code avj:200-203} 的四向描边色 {@code 0}（1.6.4 = **不透明黑**）⇒ 现代 ARGB {@code 0xFF000000}。 */
	private static final int LEVEL_TEXT_OUTLINE_COLOR = 0xFF000000;

	private MiteXpBar() {
	}

	/** canonical {@code avj:161-208}：跳跃条 / 经验条（含等级文字）。 */
	public static void extract(GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;

		if (player == null || minecraft.gameMode == null) {
			return;
		}

		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		int x = width / 2 - 91;
		int y = height - 32 + 3; // avj:170/182 var15 = var7 - 32 + 3

		if (player.jumpableVehicle() != null) {
			// avj:164-176：骑乘可跳载具时画跳跃条（填充 = bN() * (182+1)）。
			int progress = (int) (player.getJumpRidingScale() * (BAR_WIDTH + 1));
			blit(graphics, x, y, 0, 84, BAR_WIDTH, BAR_HEIGHT);

			if (progress > 0) {
				blit(graphics, x, y, 0, 89, progress, BAR_HEIGHT);
			}

			return;
		}

		if (!minecraft.gameMode.hasExperience()) {
			return;
		}

		// avj:177-207：经验条（填充 = getLevelProgress() * (182+1)）。
		int progress = (int) (player.experienceProgress * (BAR_WIDTH + 1));
		blit(graphics, x, y, 0, 64, BAR_WIDTH, BAR_HEIGHT);

		if (progress > 0) {
			blit(graphics, x, y, 0, 69, progress, BAR_HEIGHT);
		}

		// avj:189-207：等级非 0 且非书籍界面才画；四向黑描边 + 主色。
		if (player.experienceLevel != 0 && !isBookScreen(minecraft)) {
			int color = player.experienceLevel < 0 ? LEVEL_TEXT_COLOR_NEGATIVE : LEVEL_TEXT_COLOR;
			String text = Integer.toString(player.experienceLevel);
			int textX = (width - minecraft.font.width(text)) / 2;
			int textY = height - 31 - 4;
			graphics.text(minecraft.font, text, textX + 1, textY, LEVEL_TEXT_OUTLINE_COLOR, false);
			graphics.text(minecraft.font, text, textX - 1, textY, LEVEL_TEXT_OUTLINE_COLOR, false);
			graphics.text(minecraft.font, text, textX, textY + 1, LEVEL_TEXT_OUTLINE_COLOR, false);
			graphics.text(minecraft.font, text, textX, textY - 1, LEVEL_TEXT_OUTLINE_COLOR, false);
			graphics.text(minecraft.font, text, textX, textY, color, false);
		}
	}

	/** canonical {@code avj:177/189} 的 {@code !(this.g.n instanceof axf)}（{@code axf} = 书籍界面）。 */
	private static boolean isBookScreen(Minecraft minecraft) {
		Object screen = minecraft.gui.screen();
		return screen instanceof BookViewScreen || screen instanceof BookEditScreen || screen instanceof BookSignScreen;
	}

	/** R196 {@code avk.b(int,int,int,int,int,int)}：icons.png 256×256，uv 为整数像素。 */
	private static void blit(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int w, int h) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, (float) u, (float) v, w, h,
				TEXTURE_SIZE, TEXTURE_SIZE);
	}
}
