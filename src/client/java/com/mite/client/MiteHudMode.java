package com.mite.client;

/**
 * R196 {@code gui_mode} 三态（canonical {@code atv:1554-1557}）：
 * F1 在 0..2 循环，{@code aul.java:80} 的 {@code gui_mode} 是 int 而非 boolean。
 *
 * <p>逐行回码的消费方：
 * <ul>
 *   <li>{@code atv:1554-1555}：{@code ++gui_mode > 2 ⇒ 0}（三态循环）。</li>
 *   <li>{@code auu.java:19}（聊天）、{@code avj.java:113}（准星）、{@code avj.java:164/177/234/300/310/345/471}
 *       （玩家血条/食物/手持名/调试/FPS）、{@code awp.java:58}（状态框）、{@code bfe.java:958,1006}（伤害闪红）
 *       —— 全部要求 {@code gui_mode == 0}。</li>
 *   <li>{@code avj.java:61}（受伤/诅咒暗角）与 {@code bfe.java:509}（第一人称手持物）
 *       —— 只在 {@code gui_mode != 2} 时绘制 ⇒ 仅第三态（2）隐藏。</li>
 *   <li>{@code atv:2048} {@code r()} = {@code gui_mode == 0}，供其他渲染端查询。</li>
 * </ul>
 *
 * <p>映射：mode 0 = 全显示；mode 1 = 隐藏 HUD/聊天/手持名/准星，**保留**手持物与暗角；
 * mode 2 = 再隐藏手持物与暗角（现代 {@code Hud.isHidden} 只表达「HUD 隐藏」，故两种隐藏层次拆成
 * {@link #hudHidden()} 与 {@link #hideHandsAndVignette()}）。
 */
public final class MiteHudMode {
	private static int mode;

	private MiteHudMode() {
	}

	public static int mode() {
		return mode;
	}

	public static void cycle() {
		mode = (mode + 1) % 3;
	}

	/** canonical {@code gui_mode == 0} 的反面：HUD / 聊天 / 手持名 / 准星 全隐。 */
	public static boolean hudHidden() {
		return mode != 0;
	}

	/** canonical {@code gui_mode == 2}：手持物与受伤/诅咒暗角也隐藏（{@code avj:61}、{@code bfe:509}）。 */
	public static boolean hideHandsAndVignette() {
		return mode == 2;
	}

	public static void reset() {
		mode = 0;
	}
}
