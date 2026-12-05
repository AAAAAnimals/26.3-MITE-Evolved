package com.mite.client;

import com.mite.content.MiteStatsPayload;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;

import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * MITE 附加 HUD：视野变暗、渐睡淡出、诅咒通知、成就解锁通知。
 *
 * <p>R196 的「生存状态行」（心 / 吸收 / 装甲 / 营养 / 空气 / 骑乘生命）由 {@code R196SurvivalHudMixin}
 * 在 {@code Hud.extractPlayerHealth} 位置按 {@code avj.a(int,int):653-846} 重绘，**不再位于此处**。
 *
 * <p><b>2026-10-14（用户报错 #1 / 统筹裁决 a1）</b>：**删除左上角常驻文本**（饱食/营养、技能、耐久）。
 * R196 HUD 左上文本（{@code avj:294-477}）只有错误/开发/FPS 条件文本，不含常驻状态数字；
 * 三营养素与胰岛素抗性只出现于生/存/同步/判定与调试导出（{@code EntityStatsDump:229-237}），
 * 「营养不良」属物品栏状态框 {@code axp:18-135}。故此处不再渲染任何常驻数值。
 */
public class MiteHud implements HudElement {
	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		Player player = minecraft.player;

		if (player == null) {
			return;
		}

		Font font = minecraft.font;

		// R196 avj:294-477：左上角**只有**错误/开发/FPS 条件文本，**没有**常驻状态数字。
		// 2026-10-14（用户报错 #1 / 统筹裁决 a1）：删除端口原有的「饱食/营养」「技能」「耐久」左上常驻文本。
		// 三营养素与胰岛素抗性只在生/存/同步/判定与调试导出出现（jv:394-404、hn:302-304、uf:1910/1934/1938、
		// EntityStatsDump:229-237），「营养不良」属于物品栏状态框 axp:18-135；故此处不再渲染任何常驻数值。

		// R196 avj:75-77：视野变暗（vision_dimming）全屏黑色叠加，alpha = min(dimming, 0.9)。
		MiteStatsPayload stats = MiteClientStats.get();

		if (stats != null && stats.visionDimming() > 0.01F) {
			float dimming = Math.min(stats.visionDimming(), 0.9F);
			int alpha = (int) (dimming * 255.0F) << 24;
			graphics.fill(0, 0, minecraft.getWindow().getGuiScaledWidth(),
					minecraft.getWindow().getGuiScaledHeight(), alpha);
		}

		// avj:80-82/918-940: the runegate signal counter drives a solid dimension-coloured fade.
		int runegateColor = com.mite.content.MitePortalContract.runegateEffectColor(
				com.mite.content.MiteRunegate.dimensionId(player.level()), MiteRunegateClient.counter());
		if (runegateColor != 0) {
			graphics.fill(0, 0, minecraft.getWindow().getGuiScaledWidth(),
					minecraft.getWindow().getGuiScaledHeight(), runegateColor);
		}

		// R196 avj:210-232：诅咒通知。外层门 = counter>0 **且** is_cursed
		//（移除端口原「解除时显示」这一在 R196 外层门下**不可达**的分支）。
		int curseCounter = MiteClientCurse.notifyCounter();

		if (curseCounter > 0 && MiteClientCurse.cursed()) {
			// avj:213/227：Translator.get("curse.notify")，前缀 a.f = §5 深紫 (170,0,170)。
			Component text = Component.translatable("curse.notify").withStyle(ChatFormatting.DARK_PURPLE);
			int alpha = (int) (curseCounter * 256.0F / 10.0F); // avj:219 浮点式后夹 255
			if (alpha > 255) {
				alpha = 255;
			}

			int curseY = minecraft.getWindow().getGuiScaledHeight() - 59;
			if (!minecraft.gameMode.canHurtPlayer()) {
				curseY += 14; // avj:215-217：非生存下移 14
			}

			if (alpha > 0) {
				int centeredX = (minecraft.getWindow().getGuiScaledWidth() - font.width(text)) / 2;
				graphics.text(font, text, centeredX, curseY, (alpha << 24) | 0xFFFFFF);
			}
		}

		// R196 avj:100-106：渐睡淡出（`falling_asleep_counter > 0` → 全屏黑，alpha = min(255*counter/100, 255)）。
		// 计数器同 `MiteConsciousStateClient`（`bdi:64-78`：渐睡 0→100，入睡后固定 110）。
		int sleepCounter = MiteConsciousStateClient.fallingAsleepCounter();

		if (sleepCounter > 0) {
			int sleepAlpha = Math.min(255 * sleepCounter / 100, 255);
			graphics.fill(0, 0, minecraft.getWindow().getGuiScaledWidth(),
					minecraft.getWindow().getGuiScaledHeight(), sleepAlpha << 24);
		}

		// avj:294-298: first error is visible independently of the debug/FPS switches.
		String error = com.mite.content.MiteSkillDiagnostics.getErrorMessage();
		if (error != null) {
			graphics.text(font, error, 2, 2, 0xFF000000 | 16716563);
			graphics.text(font, "Press [c] to clear error message.", 2, 12, 0xFF000000 | 16716563);
		}

		// R196 awp:57-104：成就解锁滑入通知（右上，3000ms，面板贴图 + 图标 + 两行文字）。
		mite$achievementNotice(graphics, minecraft, font);
	}

	/** R196 {@code awp.a():57-104}（进度 = (now - h)/3000；{@code var3} 平方两次的缓动）。 */
	private static void mite$achievementNotice(GuiGraphicsExtractor graphics, Minecraft minecraft, Font font) {
		long start = MiteAchievementClient.noticeStartMs();

		if (start == 0L) {
			return;
		}

		double progress = (System.currentTimeMillis() - start) / 3000.0;

		if (!MiteAchievementClient.noticeChallenge() && (progress < 0.0 || progress > 1.0)) {
			MiteAchievementClient.clearNotice();
			return;
		}

		double eased = progress * 2.0;

		if (eased > 1.0) {
			eased = 2.0 - eased;
		}

		eased *= 4.0;
		eased = 1.0 - eased;

		if (eased < 0.0) {
			eased = 0.0;
		}

		eased *= eased;
		eased *= eased;

		int panelX = minecraft.getWindow().getGuiScaledWidth() - 160;
		int panelY = 0 - (int) (eased * 36.0);
		// R196 awp:4 `textures/gui/achievement/achievement_background.png`，面板 uv (96,202,160,32)（256×256）。
		graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
				Identifier.fromNamespaceAndPath("mite", "textures/gui/achievement/achievement_background.png"),
				panelX, panelY, 96.0F, 202.0F, 160, 32, 256, 256);

		if (MiteAchievementClient.noticeChallenge()) {
			// R196 awp:85-86（j=true）：仅描述，宽度 120 自动换行，色 -1。
			graphics.textWithWordWrap(font, Component.literal(MiteAchievementClient.noticeLine2()),
					panelX + 30, panelY + 7, 120, 0xFFFFFFFF);
		} else {
			// R196 awp:87-90（j=false）：首行 `achievement.get`（色 -256），次行标题（色 -1）。
			graphics.text(font, MiteAchievementClient.noticeLine1(), panelX + 30, panelY + 7, 0xFFFFFF00);
			graphics.text(font, MiteAchievementClient.noticeLine2(), panelX + 30, panelY + 18, 0xFFFFFFFF);
		}

		graphics.item(MiteAchievementClient.noticeIcon(), panelX + 8, panelY + 8);
	}
}
