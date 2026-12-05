package com.mite.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.BookSignScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;

/**
 * R196 书 GUI（canonical {@code axf}）的「宿主屏链」判据。
 *
 * <p><b>为何需要</b>：R196 的 {@code axf} **一个类**同时承担阅读 / 写作 / 签署三态（{@code axf.java:20-47} 构造按
 * {@code par3 = isWritable} 与 NBT {@code pages} 决定；{@code axf.java:61-69} 按 {@code this.d} 挂 4 个按钮或单个 Done）。
 * 26.3 把它拆成三个宿主类：{@code BookViewScreen}（阅读 + 讲台）、{@code BookEditScreen}（写作）、
 * {@code BookSignScreen}（签署）。于是「一次书 GUI 会话」在现代可能是多次 {@code Gui.setScreen}：
 *
 * <pre>
 *   世界 → BookEditScreen →（Sign 按钮）→ BookSignScreen →（Done/Finalize）→ 世界
 * </pre>
 *
 * <p>canonical 的音效时序是：{@code A_()}/{@code initGui} 播 {@code imported.random.book_open}（{@code axf.java:58}），
 * {@code b()}/{@code onGuiClosed} 播 {@code imported.random.book_close}（{@code axf.java:81}）。因为只有**一个** GUI 实例，
 * 写作→签署**内部切换不发声**。所以端口不能对每次 {@code setScreen} 都发声，必须按「链」判定：
 * 非书屏 → 书屏 播开音；书屏 → 非书屏 播合音；书屏 → 书屏 静默。
 *
 * <p>本类只提供判据，供 {@code R196BookOpenSoundMixin} / {@code R196BookCloseSoundMixin} 共用
 * （mixin 类内不得出现任何静态方法 —— P0#2 口径）。
 */
public final class W05BookScreenChain {
	private W05BookScreenChain() {
	}

	/** 该屏是否属于 R196 {@code axf} 的三态之一（阅读含讲台：26.3 的 {@code LecternScreen} 继承 {@code BookViewScreen}）。 */
	public static boolean isR196BookScreen(Screen screen) {
		return screen instanceof BookViewScreen
				|| screen instanceof MiteBookViewScreen
				|| screen instanceof BookEditScreen
				|| screen instanceof BookSignScreen;
	}
}
