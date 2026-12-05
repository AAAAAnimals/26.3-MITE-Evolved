package com.mite.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * O-265 · RS-033（阅读态）：R196（1.6.4）书屏 —— canonical {@code axf}。
 *
 * <p><b>canonical 证据（逐行）</b>
 * <ul>
 *   <li>面板：{@code axf.java:286-288} 画布 192x192，位置 {@code var4=(w-192)/2}、{@code var5=10}（**固定 y=10，不随屏幕居中**）</li>
 *   <li>页文本：{@code axf.java:326-329} 从 {@code (var4+36, var5+16+16 = 42)} 起、宽 **116**（1.6.4 行高 9px）</li>
 *   <li>页指示：{@code axf.java:324-325} 右对齐到 {@code var4+148}、y = {@code var5+16 = 26}</li>
 *   <li>翻页按钮：{@code axf.java:73-74} 自定义类 {@code axg} **23x13** —— 上一页 (38, 10+154=164)、下一页 (120,164)；
 *       贴图 {@code axg.java:14-29} 取 book.png：u = 0（常态）/23（悬停），v = **192**（下一页）/ **205**（上一页）</li>
 *   <li>底部 Done：{@code axf.java:68} **182x20** at (w/2-91, 4+192 = 196)</li>
 *   <li>翻页音效：{@code axf.java:169} {@code imported.random.book_page} 0.5F（端口已有 {@code MiteBookSounds}/相关 mixin）</li>
 * </ul>
 *
 * <p><b>与 26.3 的差（本类即修）</b>：现代 {@code BookViewScreen} 面板在 {@code backgroundTop()=2}、页文本 y=top+30、
 * 指示 y=top+16（x=148）、翻页 ImageButton (43,157)/(116,157)、底部按钮位于 {@code menuControlsTop()}。
 * 本类按上表逐项改为 R196 坐标；文本折行宽度取 R196 的 116（现代 114）。
 *
 * <p><b>三态划分（canonical 一个 {@code axf} ⇒ 现代三个宿主屏）</b>：阅读态 = 本类（F-0988 只改版式）；
 * 写作态 = {@code BookEditScreen} + {@code MiteBookEditLayoutMixin}/O-266 几何 + {@code R196BookLimitsEditScreen}
 * 的 256 字符/50 页上限；签署态 = {@code BookSignScreen} + {@code MiteBookSignLayoutMixin}/O-275 几何 +
 * {@code R196BookLimitsSignScreen} 的 16 字符标题上限。三态之间的音效由
 * {@code R196BookOpenSoundMixin}/{@code R196BookCloseSoundMixin} 以「书屏链」判据
 * （{@link W05BookScreenChain}）统一给出，与 canonical {@code axf.java:58/81} 的「一进一出各一声」对齐。
 */
public class MiteBookViewScreen extends Screen {
	private static final Identifier BOOK = Identifier.withDefaultNamespace("textures/gui/book.png");
	/** canonical axf.java:14-15 -- 192x192 canvas. */
	private static final int CANVAS = 192;
	/** canonical axf.java:288 -- fixed top offset. */
	private static final int TOP = 10;
	/** canonical axf.java:329 -- text width. */
	private static final int TEXT_WIDTH = 116;

	private final BookViewScreen.BookAccess access;
	private int page;

	public MiteBookViewScreen(BookViewScreen.BookAccess access) {
		super(Component.translatable("book.view.title"));
		this.access = access;
	}

	@Override
	protected void init() {
		int centerX = this.width / 2;
		// canonical axf.java:68 -- Done 182x20 at (w/2-91, 196)
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
				.bounds(centerX - 91, 196, 182, 20).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int left = (this.width - CANVAS) / 2;
		graphics.blit(RenderPipelines.GUI_TEXTURED, BOOK, left, TOP, 0.0F, 0.0F, CANVAS, CANVAS, 256, 256);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int left = (this.width - CANVAS) / 2;

		if (this.access.getPageCount() > 0) {
			Component pageText = this.access.getPage(this.page);
			List<FormattedCharSequence> lines = this.font.split(pageText, TEXT_WIDTH);
			int shown = Math.min(128 / 9, lines.size());

			// canonical axf.java:329 -- text at (left+36, TOP+32)
			for (int i = 0; i < shown; i++) {
				graphics.text(this.font, lines.get(i), left + 36, TOP + 32 + i * 9, 0xFF000000);
			}

			// canonical axf.java:324-325 -- indicator right-aligned at left+148, y = TOP+16
			Component indicator = Component.translatable("book.pageIndicator", this.page + 1, this.access.getPageCount());
			graphics.text(this.font, indicator, left + 148 - this.font.width(indicator), TOP + 16, 0xFF000000);
		}

		this.drawArrow(graphics, left + 120, TOP + 154, true, mouseX, mouseY);
		this.drawArrow(graphics, left + 38, TOP + 154, false, mouseX, mouseY);
	}
	/** canonical axg.java:14-29 -- 23x13; u=0/23 (hover), v=192 (next) / 205 (prev). */
	private void drawArrow(GuiGraphicsExtractor graphics, int x, int y, boolean next, int mouseX, int mouseY) {
		boolean hovered = mouseX >= x && mouseX < x + 23 && mouseY >= y && mouseY < y + 13;
		int u = hovered ? 23 : 0;
		int v = next ? 192 : 205;
		graphics.blit(RenderPipelines.GUI_TEXTURED, BOOK, x, y, (float) u, (float) v, 23, 13, 256, 256);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		int left = (this.width - CANVAS) / 2;
		int x = (int) event.x();
		int y = (int) event.y();

		if (y >= TOP + 154 && y < TOP + 154 + 13 && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
			if (x >= left + 120 && x < left + 120 + 23) {
				this.turnPage(1);
				return true;
			}

			if (x >= left + 38 && x < left + 38 + 23) {
				this.turnPage(-1);
				return true;
			}
		}

		return super.mouseClicked(event, doubleClick);
	}

	private void turnPage(int delta) {
		int next = this.page + delta;

		if (next >= 0 && next < this.access.getPageCount()) {
			this.page = next;
			// canonical axf.java:169 -- imported.random.book_page, 0.5F
			this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.5F));
		}
	}
}
