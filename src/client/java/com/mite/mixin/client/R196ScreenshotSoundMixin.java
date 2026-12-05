package com.mite.mixin.client;

import com.mite.content.MiteSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 截图快门音（canonical {@code atv:845-846}：截图键 id 60 首次按下（{@code z} 锁存）/
 * {@code atv:856-858 takeScreenshot()}）：
 * {@code sound_manager.playSound("imported.random.camera", 1.0F, 1.0F)} —— {@code bln:371}
 * {@code SoundManager.playSound(String, float, float)} = **全局 UI 音**（无位置、无衰减）。
 *
 * <p>现代入口 = {@code Screenshot.grab(Minecraft, boolean)}（截图键主路径，{@code Minecraft:29}）；
 * 在 HEAD 播 {@code SimpleSoundInstance.forUI(mite:random.camera, 1.0F, 1.0F)}（UI 音 = 非位置）。
 * 新增 mixin ⇒ 启动期实测欠账。**未游戏验证。**
 */
@Mixin(Screenshot.class)
public class R196ScreenshotSoundMixin {
	@Inject(method = "grab(Lnet/minecraft/client/Minecraft;Z)V", at = @At("HEAD"))
	private static void mite$r196CameraSound(Minecraft minecraft, boolean debugPanoramaRequested, CallbackInfo ci) {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(MiteSounds.RANDOM_CAMERA, 1.0F, 1.0F));
	}
}
