package com.mite.mixin.client;

import com.mite.content.MiteSounds;

import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 书 GUI 的「翻页」音（canonical {@code axf:167-170}：按钮回调内 {@code if (this.u != previous_page)}
 * ⇒ {@code this.f.v.a("imported.random.book_page", 0.5F, 1.0F)}）。
 *
 * <p>端口：26.3 书界面的翻页按钮为 {@code PageButton}，其 {@code playDownSound(SoundManager)}（**该类自身声明**，
 * 已 {@code javap} 自证；字节码 = {@code if (this.playTurnSound) soundManager.play(forUI(BOOK_PAGE_TURN, 1.0F))}）
 * 正是 R196 该音的等价触发点（按钮在端点不可用时 {@code active=false} ⇒ 不触发，等价于 R196 的「页号未变则不响」）。
 * ⇒ 本注入**用 R196 音替换**原版页音（音量 0.5F、音高 1.0F）并取消原版播放（避免双音）。
 *
 * <p><b>登记</b>：{@code PageButton} 也被讲台界面使用（R196 无讲台）⇒ 讲台翻页亦响 MITE 页音（无 R196 对应物）。
 * 新增 mixin ⇒ 已登记启动期实测欠账。**未游戏验证。**
 */
@Mixin(PageButton.class)
public class R196PageButtonSoundMixin {
	@Inject(method = "playDownSound", at = @At("HEAD"), cancellable = true)
	private void mite$bookPageSound(SoundManager soundManager, CallbackInfo ci) {
		soundManager.play(SimpleSoundInstance.forUI(MiteSounds.RANDOM_BOOK_PAGE, 1.0F, 0.5F));
		// 原版音（SoundEvents.BOOK_PAGE_TURN）即在本方法内播放 ⇒ 由 ci.cancel() 一并抑制（避免双音）。
		ci.cancel();
	}
}
