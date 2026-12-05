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
 * R196 书 GUI（{@code axf} = GuiScreenBook）三处音效之「开」（canonical {@code axf.java:56-58}
 * {@code A_()}/{@code initGui} 首行）：
 * <pre>
 * this.f.v.a("imported.random.book_open", 0.5F, 1.0F);   // Minecraft.sndManager.playSound(name, volume, pitch)
 * </pre>
 *
 * <p><b>注入点为何是 {@code Gui.setScreen} 而不是各宿主屏的 {@code init()}</b>：
 * <ol>
 *   <li>R196 一个 {@code axf} 管三态，26.3 拆成 {@code BookViewScreen}/{@code BookEditScreen}/{@code BookSignScreen}
 *       三个宿主类 ⇒ 逐类注入会漏（写作/签署屏就会漏音）；</li>
 *   <li>单类注入 {@code init()} 会在「写作→签署」的内部切换处再播一次开音，而 canonical 同一个 GUI 内部切换**不发声**
 *       （{@code axf} 只在 {@code initGui} 播）；</li>
 *   <li>26.3 每次 {@code Gui.setScreen} 都会调用新屏的 {@code init(w,h)}（{@code Gui.java:277-280}），
 *       所以以「非书屏 → 书屏」作为开音条件与 canonical「进入书 GUI」严格同义，且天然不会双播。</li>
 * </ol>
 *
 * <p><b>登记（有意偏差，1 项）</b>：1.6.4 在窗口尺寸变化时也会重跑 {@code initGui} ⇒ 原版会重播开音；端口不重播
 * （{@code resize} 只重排控件）。此偏差只影响「拖动窗口大小时的一声开音」，无玩法/时序影响，登记于此与回执 not_changed。
 *
 * <p><b>P0#2（2026-10-16 夜窗 r2b）</b>：播放器在普通类 {@link MiteBookSounds}；**本 mixin 类内不得出现任何静态方法**
 * （{@code MixinApplicatorStandard.checkMethodVisibility} 会对非 private 静态方法硬失败 ⇒ 进世界失败）。
 *
 * <p>合音见 {@link R196BookCloseSoundMixin}，翻页音见 {@link R196PageButtonSoundMixin}。**未游戏验证。**
 */
@Mixin(Gui.class)
public class R196BookOpenSoundMixin {
	@Inject(method = "setScreen", at = @At("HEAD"))
	private void mite$bookOpenSound(Screen screen, CallbackInfo ci) {
		Gui self = (Gui) (Object) this;

		if (!W05BookScreenChain.isR196BookScreen(self.screen()) && W05BookScreenChain.isR196BookScreen(screen)) {
			MiteBookSounds.play(MiteSounds.RANDOM_BOOK_OPEN, 0.5F);
		}
	}
}
