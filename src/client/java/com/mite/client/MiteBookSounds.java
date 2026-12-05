package com.mite.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

/**
 * R196 书 GUI 音效（{@code axf} = GuiScreenBook）的客户端播放器。
 *
 * <p><b>为何独立成类（P0#2，2026-10-16 夜窗 r2b）</b>：原实现在 {@code R196BookOpenSoundMixin} 内放了
 * {@code static void mite$play(...)}，且被 {@code R196BookCloseSoundMixin} 跨类调用 ⇒ **非 private 静态方法**，
 * Mixin 硬失败（{@code MixinApplicatorStandard.checkMethodVisibility}）⇒ **进世界失败/客户端断连**（不产生 crash-report）。
 * ⇒ 现把播放器移到普通类；**mixin 类内不再保留任何静态方法**（本轮起作为口径）。
 *
 * <p>canonical：{@code axf:58/81/169} = {@code this.f.v.a("imported.random.book_{open,close,page}", volume, 1.0F)}
 * ⇒ 现代 {@code SoundManager.play(SimpleSoundInstance.forUI(event, pitch=1.0F, volume))}。
 */
public final class MiteBookSounds {
	private MiteBookSounds() {
	}

	/** R196 {@code this.f.v.a(name, volume, pitch=1.0F)}（{@code f.v} = SoundManager）。 */
	public static void play(SoundEvent event, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, 1.0F, volume));
	}
}
