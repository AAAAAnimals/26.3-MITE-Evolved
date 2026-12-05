package com.mite.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.List;

/**
 * O-265 · RS-032：R196（1.6.4）村民交易屏（canonical {@code axw}/{@code axx}/{@code vz}）——**176x166**。
 *
 * <p><b>canonical 证据（逐项）</b>
 * <ul>
 *   <li>面板：{@code axw.java:22-23/77} {@code var4=(w-176)/2, var5=(h-166)/2}，贴图 {@code textures/gui/container/villager.png}
 *       （R196 为 176x166 版式；26.3 为 276x166 + 交易列表）</li>
 *   <li>标题：{@code axw:32} 居中于 y=6；{@code container.inventory} 在 (8, 166-96+2 = 72)</li>
 *   <li>所选交易的三件物品显示：{@code axw:111-131} —— A (36,24)、B (62,24)、产出 (120,24)，均为 16x16 物品；
 *       悬停出 {@code a(stack, x, y)} 即标准物品提示</li>
 *   <li>缺货/箭头装饰：{@code axw:83-88} 在 {@code (83,21)} 与 {@code (83,51)} 画 (u=212,v=0,28x21)</li>
 *   <li>上/下一笔交易：{@code axw:24-25} {@code axx} 按钮 **12x19**，上一笔 (var4+36-19, var5+23)=(17,23)、
 *       下一笔 (var4+120+27, var5+23)=(147,23)；{@code axx:11-31} 贴图取 villager.png：
 *       u = 176（可用）/188（悬停）/200（禁用），v = 0（下一笔）/19（上一笔）</li>
 *   <li>槽位：输入 (36,53)/(62,53)、产出 (120,53)、玩家 8,84+18r / 8,142 —— 由 {@code MiteMerchantMenuMixin} 搬到该坐标</li>
 * </ul>
 *
 * <p><b>登记</b>：① R196 一次只显示**一笔**交易（用上/下按钮切换），26.3 是 7 行列表 ⇒ 本屏按 R196 单笔显示；
 * ② 现代的交易列表/滚动条/折扣划线 sprite 在 R196 不存在，故不画；③ 交易按钮 = 点击槽位本身（R196 用「点结果槽取走」），
 * 本屏保留菜单槽点击，不加额外 Trade 按钮。
 */
public class MiteMerchantScreen extends AbstractContainerScreen<MerchantMenu> {
	private static final Identifier VILLAGER = Identifier.withDefaultNamespace("textures/gui/container/villager.png");
	/** R196 {@code axw.x}：当前显示的交易下标。 */
	private int selected;
	private Button nextButton;
	private Button prevButton;

	public MiteMerchantScreen(MerchantMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 166);
		this.inventoryLabelY = 72; // canonical axw:33 -- this.d - 96 + 2
	}

	@Override
	protected void init() {
		super.init();
		// canonical axw:24-25 -- axx buttons are 12x19 at (147,23) (next) and (17,23) (prev)
		this.nextButton = this.addRenderableWidget(Button.builder(Component.empty(), button -> cycle(1))
				.bounds(this.leftPos + 147, this.topPos + 23, 12, 19).build());
		this.prevButton = this.addRenderableWidget(Button.builder(Component.empty(), button -> cycle(-1))
				.bounds(this.leftPos + 17, this.topPos + 23, 12, 19).build());
	}

	/**
	 * canonical {@code axw.a(GuiButton):47-69} + {@code vz.e(int):44-46}：切换只做
	 * {@code merchant.c(index)}（现代等价 {@code MerchantMenu.setSelectionHint}），
	 * **不动玩家物品栏**；26.3 {@code MerchantMenu.tryMoveItems} 会自动把付款物搬进交易槽，R196 没有该行为，
	 * 故此处不得调用（2026-10-29 修复 m01922「按箭头绿宝石自动进交易栏」）。
	 */
	private void cycle(int delta) {
		List<MerchantOffer> offers = this.menu.getOffers();

		if (offers.isEmpty()) {
			return;
		}

		// canonical axw:41-42 -- 不循环：next 只在 index<size-1 可用，prev 只在 index>0 可用
		int next = Math.clamp(this.selected + delta, 0, offers.size() - 1);

		if (next == this.selected) {
			return;
		}

		this.selected = next;
		this.menu.setSelectionHint(this.selected);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		graphics.blit(RenderPipelines.GUI_TEXTURED, VILLAGER, this.leftPos, this.topPos, 0.0F, 0.0F, 176, 166, 256, 256);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		MerchantOffer offer = this.currentOffer();
		applyButtonState();

		if (offer == null) {
			return;
		}

		ItemStack costA = offer.getCostA();
		ItemStack costB = offer.getCostB();
		ItemStack result = offer.getResult();
		int xo = this.leftPos;
		int yo = this.topPos;
		// canonical axw:111-131 -- A (36,24) / B (62,24) / result (120,24)
		drawItem(graphics, costA, xo + 36, yo + 24, mouseX, mouseY);
		drawItem(graphics, costB, xo + 62, yo + 24, mouseX, mouseY);
		drawItem(graphics, result, xo + 120, yo + 24, mouseX, mouseY);

		this.drawArrow(graphics, this.nextButton, true);
		this.drawArrow(graphics, this.prevButton, false);

		if (offer.isOutOfStock()) {
			// canonical axw:83-88 -- the two 28x21 decorators at (83,21) and (83,51)
			graphics.blit(RenderPipelines.GUI_TEXTURED, VILLAGER, xo + 83, yo + 21, 212.0F, 0.0F, 28, 21, 256, 256);
			graphics.blit(RenderPipelines.GUI_TEXTURED, VILLAGER, xo + 83, yo + 51, 212.0F, 0.0F, 28, 21, 256, 256);
		}
	}

	private void drawItem(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, int mouseX, int mouseY) {
		if (stack.isEmpty()) {
			return;
		}

		graphics.item(stack, x, y);
		graphics.itemDecorations(this.font, stack, x, y);

		if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
			graphics.setTooltipForNextFrame(this.font, stack, mouseX, mouseY);
		}
	}

	/** canonical {@code axx:11-31}：12x19 按钮，u = 176（可用）/176+b=188（悬停）/176+2b=200（禁用），v = 0（下一笔）/19（上一笔）。 */
	private void drawArrow(GuiGraphicsExtractor graphics, Button button, boolean next) {
		int u = 176;

		if (!button.active) {
			u = 200; // axx:19-20 -- !h 时 u += this.b * 2
		} else if (button.isHoveredOrFocused()) {
			u = 188; // axx:21-22 -- 悬停时 u += this.b
		}

		int v = next ? 0 : 19;
		graphics.blit(RenderPipelines.GUI_TEXTURED, VILLAGER, button.getX(), button.getY(), (float) u, (float) v,
				12, 19, 256, 256);
	}

	/**
	 * canonical {@code axw.c():36-44}：每帧按当前视图刷新按钮可用性 ——
	 * {@code v.h = x < size-1}（下一笔）、{@code w.h = x > 0}（上一笔）。
	 * 只有一笔交易时两个箭头都禁用（董事长 m01922 期望）。禁用态画 u=224 的灰箭头（{@code axw:26-27/axx}）。
	 */
	private void applyButtonState() {
		List<MerchantOffer> offers = this.menu.getOffers();
		int size = offers.isEmpty() ? 1 : offers.size();

		if (this.selected >= size) {
			this.selected = size - 1;
		}

		this.nextButton.active = this.selected < size - 1;
		this.prevButton.active = this.selected > 0;
	}

	private MerchantOffer currentOffer() {		List<MerchantOffer> offers = this.menu.getOffers();

		if (offers.isEmpty()) {
			return null;
		}

		if (this.selected >= offers.size()) {
			this.selected = 0;
		}

		return offers.get(this.selected);
	}
}
