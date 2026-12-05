package com.mite.mixin.client;

import com.mite.client.MiteClientCurse;
import com.mite.client.MiteClientStats;
import com.mite.content.MiteCurse;
import com.mite.content.MiteStatsPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.InventoryMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code axp}（玩家背包 GUI）的**效果栏**：在背包面板**左侧**绘制
 * malnourished / insulin / cursed 三个 140×32 盒子（含 hover tooltip）。canonical 逐行：
 * <ul>
 *   <li>{@code axp:160-171}：盒框取自 GUI 纹理 uv {@code (0,166,140,32)}，位置 {@code (guiLeft-128, guiTop)}；
 *       每盒 {@code var2 += 33}（{@code num_effects>5} 时为 {@code 132/(n-1)}，端口按 ≤5 近似）；</li>
 *   <li>malnourished 图标 {@code MITE_icons uv=(18,198,18,18)}，副行在 {@code effect.malnourished.slowHealing}/
 *       {@code plus50PercentHunger} 间闪烁（{@code (worldTime-initial_tick)/100%2}）；</li>
 *   <li>insulin 图标 {@code uv=(54,198,18,18)}（R196 另叠 {@code sugar_icon}）＋ {@code effect.insulinResistance}；</li>
 *   <li>cursed 图标 {@code uv=(0,198,18,18)} ＋ {@code effect.cursed}，副行 = {@code curse_effect_known ? curse.<key>.name
 *       : curse.unknown}（{@code axp:168}）；</li>
 *   <li>{@code axp:62-85 drawCurseBoxTooltip}：hover 且 {@code is_cursed && curse_effect_known} ⇒ 显示
 *       {@code curse.<key>.desc}（`|` 分行）。</li>
 * </ul>
 *
 * <p>insulin 盒**忠实口径**（2026-10-14 修正，跨域派单）：门 = {@code uf.isInsulinResistant():2837} = **等级存在**
 * （{@code EnumInsulinResistanceLevel} 阈值 **48000/96000/144000** → mild/moderate/severe，非 `>0`）；图标按**等级色**
 * 着色（{@code a.o}(255,255,85)/{@code a.g}(255,170,0)/{@code a.m}(255,85,85)，{@code axp:146-148}）；副行 = R196
 * {@code ma.a(getInsulinResistance())} = **tick → 时长**（{@code h:mm:ss}/{@code mm:ss}），**非 raw tick**。
 *
 * <p><b>登记（近似/缺口）</b>：① {@code initial_tick} = **GUI 首次绘制时的世界时间**（懒捕获；R196 为 GUI 打开时刻，差 ≤1 tick）；
 * ② {@code sugar_icon} 底图**已补**（{@code axp:144} = vanilla {@code textures/items/sugar.png} 16×16 @ boxLeft+7/boxTop+8）；
 * ③ 盒栏**不改变** GUI 宽度（R196 亦为在面板左侧叠画）；④ 跨域登记：{@code uf.canMetabolizeFoodSugars}（{@code :2840}）与
 * {@code EnumInsulinResistanceLevel} 的**内容层移植**（影响糖代谢玩法，非仅显示）**归食物系统**——本 mixin 只内联阈值/颜色用于显示。
 * 纹理取自 R196 原包（{@code assets/mite/textures/gui/mite_icons.png} 与 {@code .../container/mite_inventory.png}）。
 */
@Mixin(AbstractContainerScreen.class)
public abstract class R196StatusBoxesMixin {
	@Shadow protected int leftPos;
	@Shadow protected int topPos;

	@Unique
	private static final Identifier MITE$BOX_TEX =
			Identifier.fromNamespaceAndPath("mite", "textures/gui/container/mite_inventory.png");

	@Unique
	private static final Identifier MITE$ICONS_TEX =
			Identifier.fromNamespaceAndPath("mite", "textures/gui/mite_icons.png");

	@Unique
	private static final int MITE$WHITE = 0xFFFFFFFF;

	@Unique
	private static final int MITE$GRAY = 0xFF7F7F7F;

	/** R196 {@code axp.initial_tick}：GUI 打开时的世界时间（malnourished 副行闪烁相位）。 */
	@Unique
	private long mite$initialTick = -1L;

	// AbstractRecipeBookScreen calls extractContents directly, bypassing extractRenderState in this superclass.
	@Inject(method = "extractContents", at = @At("TAIL"))
	private void mite$r196StatusBoxes(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick,
			CallbackInfo ci) {
		AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;

		if (!(self.getMenu() instanceof InventoryMenu)) {
			return;
		}

		MiteStatsPayload stats = MiteClientStats.get();

		if (stats == null) {
			return;
		}

		Font font = Minecraft.getInstance().font;
		int boxLeft = this.leftPos - 128;
		int boxTop = this.topPos;
		// J1-09: axp.g():96-190 one column, spacing 33 or 132/(n-1) when n>5, vanilla effects after MITE boxes.
		java.util.Collection<net.minecraft.world.effect.MobEffectInstance> effects = Minecraft.getInstance().player == null
				? java.util.List.of() : Minecraft.getInstance().player.getActiveEffects();
		int numEffects = effects.size() + (stats.malnourished() ? 1 : 0)
				+ (mite$insulinLevel(stats.insulin()) != 0 ? 1 : 0) + (MiteClientCurse.cursed() ? 1 : 0);
		int step = numEffects > 5 ? 132 / (numEffects - 1) : 33;

		if (stats.malnourished()) {
			this.mite$drawBox(graphics, boxLeft, boxTop);
			this.mite$drawIcon(graphics, boxLeft, boxTop, 18);
			graphics.text(font, Component.translatable("effect.malnourished"), boxLeft + 27, boxTop + 7, MITE$WHITE);
			long now = Minecraft.getInstance().level == null ? 0L : Minecraft.getInstance().level.getGameTime();
			if (this.mite$initialTick < 0L) {
				this.mite$initialTick = now; // R196 axp.initial_tick：GUI 打开时的世界时间
			}
			String blink = (now - this.mite$initialTick) / 100 % 2 == 0 ? "effect.malnourished.slowHealing"
					: "effect.malnourished.plus50PercentHunger";
			graphics.text(font, Component.translatable(blink), boxLeft + 27, boxTop + 17, MITE$GRAY);
			boxTop += step;
		}

		int insulinLevel = mite$insulinLevel(stats.insulin()); // R196 uf.isInsulinResistant():2315 = level != null
		if (insulinLevel != 0) {
			this.mite$drawBox(graphics, boxLeft, boxTop);
			// R196 axp:144：先画 **vanilla 糖** 底图（`textures/items/sugar.png`，16x16 @ (boxLeft+7, boxTop+8)）。
			graphics.blit(RenderPipelines.GUI_TEXTURED,
					Identifier.withDefaultNamespace("textures/item/sugar.png"), boxLeft + 7, boxTop + 8, 0.0F, 0.0F, 16,
					16, 16, 16);
			// R196 axp:146-148：图标 uv (54,198,18,18) 按**等级色**着色（mild=a.o/moderate=a.g/severe=a.m）。
			graphics.blit(RenderPipelines.GUI_TEXTURED, MITE$ICONS_TEX, boxLeft + 6, boxTop + 7, 54.0F, 198.0F, 18, 18,
					256, 256, mite$insulinColor(insulinLevel));
			graphics.text(font, Component.translatable("effect.insulinResistance"), boxLeft + 27, boxTop + 7, MITE$WHITE);
			// R196 axp:155 `ma.a(getInsulinResistance())` = tick → h:mm:ss / mm:ss（非 raw tick）。
			graphics.text(font, Component.literal(mite$formatTicks(stats.insulin())), boxLeft + 27, boxTop + 17,
					MITE$GRAY);
			boxTop += step;
		}

		if (MiteClientCurse.cursed()) {
			this.mite$drawBox(graphics, boxLeft, boxTop);
			this.mite$drawIcon(graphics, boxLeft, boxTop, 0);
			graphics.text(font, Component.translatable("effect.cursed"), boxLeft + 27, boxTop + 7, MITE$WHITE);
			graphics.text(font, mite$curseSubtitle(), boxLeft + 27, boxTop + 17, MITE$GRAY);
			boxTop += step;
		}

		for (net.minecraft.world.effect.MobEffectInstance effect : com.google.common.collect.Ordering.natural().sortedCopy(effects)) {
			this.mite$drawBox(graphics, boxLeft, boxTop);
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
					net.minecraft.client.gui.Hud.getMobEffectSprite(effect.getEffect()), boxLeft + 6, boxTop + 7, 18, 18);
			net.minecraft.network.chat.MutableComponent name = effect.getEffect().value().getDisplayName().copy();
			int amp = effect.getAmplifier(); // axp:176-182 only II..IV suffixes
			if (amp >= 1 && amp <= 3) {
				name.append(" " + (amp == 1 ? "II" : amp == 2 ? "III" : "IV"));
			}
			graphics.text(font, name, boxLeft + 27, boxTop + 7, MITE$WHITE);
			graphics.text(font, net.minecraft.world.effect.MobEffectUtil.formatDuration(effect, 1.0F,
					Minecraft.getInstance().level.tickRateManager().tickrate()), boxLeft + 27, boxTop + 17, MITE$GRAY);
			boxTop += step;
		}
	}

	/** J1-08: axp.A_():16-24 shifts the panel right when any status box / effect is shown. */
	@Inject(method = "init", at = @At("TAIL"))
	private void mite$r196ShiftPanel(CallbackInfo ci) {
		AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
		if (!(self instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)) return;
		Minecraft mc = Minecraft.getInstance();
		MiteStatsPayload stats = MiteClientStats.get();
		boolean any = (mc.player != null && !mc.player.getActiveEffects().isEmpty())
				|| (stats != null && (stats.malnourished() || mite$insulinLevel(stats.insulin()) != 0))
				|| MiteClientCurse.cursed();
		if (any) {
			this.leftPos = 160 + (self.width - this.imageWidth - 200) / 2;
		}
	}

	@Shadow protected int imageWidth;

	@Inject(method = "extractTooltip", at = @At("TAIL"))
	private void mite$r196StatusBoxTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;

		if (!(self.getMenu() instanceof InventoryMenu)) {
			return;
		}

		MiteStatsPayload stats = MiteClientStats.get();

		if (stats == null) {
			return;
		}

		// J1-06: axp:26-60 malnourished / insulin box tooltips.
		int tipLeft = this.leftPos - 128;
		int tipTop = this.topPos;
		if (stats.malnourished()) {
			if (mouseX >= tipLeft && mouseX <= tipLeft + 123 && mouseY >= tipTop && mouseY <= tipTop + 31) {
				String key = "effect.malnourished." + (stats.protein() == 0 ? "protein" : "phytonutrients");
				graphics.setTooltipForNextFrame(Component.literal(Component.translatable("effect.malnourished.general").getString()
						+ "\n\n" + Component.translatable(key).getString()), mouseX, mouseY);
			}
			tipTop += 33;
		}
		int tipLevel = mite$insulinLevel(stats.insulin());
		if (tipLevel != 0 && mouseX >= tipLeft && mouseX <= tipLeft + 123 && mouseY >= tipTop && mouseY <= tipTop + 31) {
			String name = tipLevel == 1 ? "mild" : tipLevel == 2 ? "moderate" : "severe";
			graphics.setTooltipForNextFrame(Component.translatable("effect.insulinResistance." + name), mouseX, mouseY);
		}

		if (!MiteClientCurse.cursed() || !MiteClientCurse.known()) {
			return;
		}

		MiteCurse curse = MiteCurse.byId(MiteClientCurse.curseId());

		if (curse == null) {
			return;
		}

		// canonical axp.drawCurseBoxTooltip：命中盒（含前两盒的 y 偏移）才显示 curse.<key>.desc（`|` 换行）。
		int boxLeft = this.leftPos - 128;
		int boxTop = this.topPos;
		if (stats.malnourished()) {
			boxTop += 33;
		}
		if (mite$insulinLevel(stats.insulin()) != 0) { // J1-07: axp:72 isInsulinResistant()
			boxTop += 33;
		}

		if (mouseX >= boxLeft && mouseX <= boxLeft + 123 && mouseY >= boxTop && mouseY <= boxTop + 31) {
			// R196 Curse.getTooltip()：StringHelper.explode(Translator.get("curse.<key>.desc"), "\\|") ⇒ 分隔符是**普通 `|`**（非 `\|`）。
			String desc = Component.translatable("curse." + curse.key + ".desc").getString().replace("|", "\n");
			graphics.setTooltipForNextFrame(Component.literal(desc), mouseX, mouseY);
		}
	}

	@Unique
	private void mite$drawBox(GuiGraphicsExtractor graphics, int x, int y) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, MITE$BOX_TEX, x, y, 0.0F, 166.0F, 140, 32, 256, 256);
	}

	@Unique
	private void mite$drawIcon(GuiGraphicsExtractor graphics, int boxLeft, int boxTop, int iconU) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, MITE$ICONS_TEX, boxLeft + 6, boxTop + 7, (float) iconU, 198.0F, 18,
				18, 256, 256);
	}

	@Unique
	private static Component mite$curseSubtitle() {
		if (!MiteClientCurse.known()) {
			return Component.translatable("curse.unknown");
		}

		MiteCurse curse = MiteCurse.byId(MiteClientCurse.curseId());

		return curse == null ? Component.translatable("curse.unknown")
				: Component.translatable("curse." + curse.key + ".name");
	}

	/** R196 {@code EnumInsulinResistanceLevel.getInsulinResistanceLevel(int)}：阈值 48000/96000/144000 → mild/moderate/severe；否则 0（= 不显示盒）。 */
	@Unique
	private static int mite$insulinLevel(int insulin) {
		if (insulin >= 144000) {
			return 3;
		}
		if (insulin >= 96000) {
			return 2;
		}
		if (insulin >= 48000) {
			return 1;
		}
		return 0;
	}

	/** R196 等级色 {@code a.o}(255,255,85)/{@code a.g}(255,170,0)/{@code a.m}(255,85,85) → ARGB。 */
	@Unique
	private static int mite$insulinColor(int level) {
		return switch (level) {
			case 1 -> 0xFFFFFF55;
			case 2 -> 0xFFFFAA00;
			case 3 -> 0xFFFF5555;
			default -> MITE$WHITE;
		};
	}

	/** R196 {@code ma.a(int):6-17}：tick → 时长（{@code var1=ticks/20} 秒；{@code h:mm:ss} 或 {@code mm:ss}）。 */
	@Unique
	private static String mite$formatTicks(int ticks) {
		int seconds = ticks / 20;
		int minutes = seconds / 60;
		seconds %= 60;
		int hours = minutes / 60;

		if (hours > 0) {
			minutes %= 60;
			return hours + ":" + (minutes < 10 ? "0" : "") + minutes + ":" + (seconds < 10 ? "0" : "") + seconds;
		}

		return minutes + ":" + (seconds < 10 ? "0" : "") + seconds;
	}
}
