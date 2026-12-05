package com.mite.mixin.client;

import com.mite.client.W01CommandSignalsClient;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code bln:140-156}：整个每 tick 的音乐调度器被 {@code if (!Main.is_MITE_DS && !muted)} 包住，
 * 因此静音期间倒计时 {@code this.m} 不递减、{@code this.l.nextInt(12000)}（{@code bln:148}）与曲目抽取都不执行。
 *
 * <p>26.3 的对应物是 {@link MusicManager#tick()}（{@code reference/mc-26.3-src/net/minecraft/client/sounds/
 * MusicManager.java:33-62}，其 RNG 抽取在 {@code :49} {@code Mth.nextInt(random, 0, music.minDelay()/2)} 与
 * {@code :54} {@code gameMusicFrequency.getNextSongDelay(...)} → {@code :185} {@code Mth.nextInt(random, min, max)}）。
 * 在 HEAD 取消整个 tick，等价于 canonical 把这些状态与 RNG 操作一起挂在静音门之后。
 *
 * <p>提醒（父窗注意）：{@code SoundEngine.play} 的静音门（{@code W01MuteSoundMixin}）只能拦「发声」，
 * 拦不住调度器先把倒计时和抽签推进掉；若要完全对齐 {@code bln:140}，就必须在本类落点。
 *
 * <p><b>主窗 2026-10-27 第 3 批指示（已生效）</b>：音乐调度器的 {@code nextInt(12000)} 必须留在静音门
 * <em>之前</em>，即静音只挡发声、不冻结调度器。因此本类<b>保持未登记</b>（不进 {@code mite.client.mixins.json}），
 * 当前行为 = 宿主调度器照常推进并抽签、只在 {@code SoundEngine.play} 处被丢弃，与 canonical {@code bln:141}
 * 的「静音时整段不跑」保留一处已知差异（已在 {@code results-060.json} 登记为协调员裁定项）。
 *
 * <p><b>注册由主窗持有</b>：若日后改判为 canonical 语义，把 {@code "W01MusicSuppressMixin"} 加进
 * {@code mite-mod/src/client/resources/mite.client.mixins.json} 的 {@code client} 数组
 * （挨着 {@code "W01MuteSoundMixin"}）即一键启用；若不需要该备选，可整文件删除，不影响任何现有行为。
 */
@Mixin(MusicManager.class)
public class W01MusicSuppressMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void mite$r196MuteMusicTicker(CallbackInfo ci) {
		if (W01CommandSignalsClient.muted()) {
			ci.cancel();
		}
	}
}
