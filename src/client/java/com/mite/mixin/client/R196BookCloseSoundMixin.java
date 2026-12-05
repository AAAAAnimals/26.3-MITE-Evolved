package com.mite.mixin.client;

import com.mite.client.MiteBookSounds;
import com.mite.client.W05BookScreenChain;
import com.mite.content.MiteSounds;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 书 GUI 的「合」音（canonical {@code axf.java:79-82} {@code b()}/{@code onGuiClosed}）：
 * <pre>
 * this.f.v.a("imported.random.book_close", 2.0F, 1.0F);
 * </pre>
 *
 * <p><b>注入点为何是 {@code Gui.setScreen} 而不是 {@code Screen.onClose()}</b>（改自上一版）：
 * <ol>
 *   <li>{@code onClose()} 只是**一条**关闭路径（ESC / Done 按钮会走它），而 26.3 还有
 *       {@code setScreen(other)} 直换（死亡屏、维度切换、断线回标题）、{@code Gui.setScreen(null)} 等路径，
 *       它们**不调用 {@code onClose()}** ⇒ 以 {@code onClose} 为注入点会漏音（=「zero sound」）；
 *   <li>canonical {@code onGuiClosed} 的现代对应物是 {@code Screen.removed()}，而 {@code removed()} 的唯一上游就是
 *       {@code Gui.setScreen}（{@code Gui.java:244-250} 对旧屏调用 {@code removed()}）⇒ 注入 {@code setScreen} HEAD
 *       与 canonical 时序严格同义，且**覆盖全部关闭路线**；
 *   <li>上一版用 {@code instanceof BookViewScreen} 限定，而端口阅读屏是 {@code MiteBookViewScreen extends Screen}
 *       （**不是** BookViewScreen）⇒ 阅读屏关闭时从来没有合音（=「zero sound」第二条）。现改用
 *       {@link W05BookScreenChain#isR196BookScreen}，覆盖阅读/写作/签署三态；
 *   <li>「书屏 → 书屏」（写作→签署）不发声，与 canonical 同一 GUI 内部切换一致（不产生多余的一对合/开音）。</li>
 * </ol>
 *
 * <p>音量 2.0F、音高 1.0F。
 *
 * <p><b>P0#2（2026-10-16 夜窗 r2b）</b>：播放器在普通类 {@link MiteBookSounds}；**本 mixin 类内不得出现任何静态方法**。
 *
 * <p>开音见 {@link R196BookOpenSoundMixin}。**未游戏验证。**
 */
@Mixin(Gui.class)
public class R196BookCloseSoundMixin {
	@Inject(method = "setScreen", at = @At("HEAD"))
	private void mite$bookCloseSound(Screen screen, CallbackInfo ci) {
		Gui self = (Gui) (Object) this;

		if (W05BookScreenChain.isR196BookScreen(self.screen()) && !W05BookScreenChain.isR196BookScreen(screen)) {
			MiteBookSounds.play(MiteSounds.RANDOM_BOOK_CLOSE, 2.0F);
		}
	}
}
