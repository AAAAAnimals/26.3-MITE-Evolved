package com.mite.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * R196 手持名计数状态机 + 绘制（canonical {@code avj:1048-1064} 计时 / {@code avj:234-263} 绘制）。
 *
 * <pre>
 * // avj:1048-1064（每 tick）
 * this.i++;
 * if (this.g.h != null) {
 *    ye var1 = this.g.h.bn.getCurrentItemStack();
 *    if (var1 == null) { this.q = 0; }
 *    else if (var1.getMITEStyleDisplayName().equals(this.last_highlighting_item_stack_text)) { if (this.q > 0) this.q--; }
 *    else { this.q = 40; }
 *    this.r = var1;
 * }
 * // avj:234-263（每帧，门 = D && gui_mode == 0）
 * if (this.q > 0 && this.r != null) {
 *    String var36 = this.r.getMITEStyleDisplayName();
 *    int x = (W - fr.a(var36)) / 2;  int y = H - 59;  if (!生存) y += 14;
 *    int alpha = (int)(this.q * 256.0F / 10.0F); if (alpha > 255) alpha = 255;
 *    if (alpha > 0) 画 var36（**无 backdrop**）;
 *    this.last_highlighting_item_stack_text = var36;   // ★ 只在绘制门内更新
 * }
 * if (this.r == null) { this.last_highlighting_item_stack_text = null; }   // 同门内
 * </pre>
 *
 * <p><b>要点</b>：① 比较键 = **MITE 样式显示名文本**（非物品身份/hoverName）；② 命中间隔 = **固定 40**（**无**
 * {@code notificationDisplayTime} 乘子）；③ 空手 ⇒ {@code q = 0}；④ {@code lastDrawnText} **只在绘制门内**更新
 * ⇒ 开关关闭期间保持陈旧，比较恒不中 ⇒ {@code q} 恒 40（**canonical 行为，不“修正”**）；
 * ⑤ {@code gui_mode == 0} 由现代 {@code Hud.extractRenderState} 的 {@code !isHidden} 承担（本类不在隐藏时被调用）。
 */
public final class MiteHeldItemName {
	/** canonical {@code avj.q}。 */
	private static int q;
	/** canonical {@code avj.r}。 */
	private static ItemStack current;
	/** canonical {@code avj.last_highlighting_item_stack_text}。 */
	private static String lastDrawnText;

	private MiteHeldItemName() {
	}

	/** canonical {@code avj:1048-1064}：{@code selected == null} ⇒ 空手。 */
	public static void tick(ItemStack selected) {
		if (selected == null) {
			q = 0;
		} else if (MiteItemStyleName.displayName(selected).equals(lastDrawnText)) {
			if (q > 0) {
				q--;
			}
		} else {
			q = 40;   // 固定 40（非 notificationDisplayTime 乘子）
		}

		current = selected;
	}

	/** canonical {@code avj:231}：显示诅咒通知的同一帧把 {@code q} 清零（与诅咒行互斥）。 */
	public static void markCurseDrawn() {
		q = 0;
	}

	/** canonical {@code avj:234-263}：在 {@code Hud.extractSelectedItemName} 内调用（该处即绘制门内）。 */
	public static void draw(GuiGraphicsExtractor graphics) {
		if (!MiteClientOptions.heldItemTooltips()) {
			return;                                        // D 关 ⇒ 完全不画，且**不**更新 lastDrawnText（canonical）
		}

		if (q > 0 && current != null && !current.isEmpty()) {
			Minecraft minecraft = Minecraft.getInstance();
			String text = MiteItemStyleName.displayName(current);
			int x = (graphics.guiWidth() - minecraft.font.width(text)) / 2;   // 以不带格式文本宽居中
			int y = graphics.guiHeight() - 59;

			if (minecraft.gameMode == null || !minecraft.gameMode.canHurtPlayer()) {
				y += 14;                                   // 非生存 +14
			}

			int alpha = (int) (q * 256.0F / 10.0F);

			if (alpha > 255) {
				alpha = 255;
			}

			if (alpha > 0) {
				graphics.text(minecraft.font, text, x, y, (alpha << 24) | 0xFFFFFF);   // 无 backdrop
			}

			lastDrawnText = text;
		}

		if (current == null) {
			lastDrawnText = null;
		}
	}
}
