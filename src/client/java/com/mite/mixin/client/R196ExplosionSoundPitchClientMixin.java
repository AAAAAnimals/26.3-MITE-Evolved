package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.R196ExplosionPitchPayload;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.client.multiplayer.ClientLevel;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 客户端爆炸音高：改用服务端在 finalize 时算好的 pitch，并让客户端**不再自己抽随机**。
 *
 * <p>canonical：{@code reference/MITE-R196-verified-src/abr.java:213-215} —— 音高由服务端两次世界
 * {@code nextFloat} 算出后随爆炸包下发；客户端播放时只是「用这个值」，没有任何随机抽取。
 *
 * <p>现代现状（{@code reference/mc-26.3-src}）：
 * <ul>
 *   <li>{@code ClientboundExplodePacket} 没有 pitch 字段（55 行 record，字段见
 *       {@code ClientboundExplodePacket.java}）。</li>
 *   <li>{@code ClientPacketListener.handleExplosion:1341-1352} 在客户端用
 *       {@code this.minecraft.level.getRandom().nextFloat()} 抽两次现算
 *       {@code (1.0F + (a - b) * 0.2F) * 0.7F}。</li>
 * </ul>
 *
 * <p>本混入做两件事：
 * <ol>
 *   <li>{@code @ModifyExpressionValue} 把 {@code Level.getRandom()} 的返回值换成一次性临时源
 *       ⇒ 那两次 {@code nextFloat()} 不再消耗客户端世界 RNG（抽到的值本就被下面的 redirect 丢弃）。</li>
 *   <li>{@code @Redirect} 拦 {@code playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;
 *       Lnet/minecraft/sounds/SoundSource;FFZ)V}，若 {@link R196ExplosionPitchPayload} 有同中心的
 *       pending 音高则用它，否则退回现代传进来的 pitch（非 R196 爆炸保持原行为）。</li>
 * </ol>
 *
 * <p><b>注册待主窗</b>：{@code "R196ExplosionSoundPitchClientMixin"} 必须放进**客户端**混入配置
 * （若 {@code mite.mixins.json} 只有单一 {@code mixins} 列表，需要主窗决定：可直接并入——本类仅在被引用
 * 于客户端加载时应用；但 {@code ClientPacketListener} 在专用服务器不存在，严格做法是 dev/客户端专属配置）。
 */
@Mixin(ClientPacketListener.class)
public abstract class R196ExplosionSoundPitchClientMixin {

	@ModifyExpressionValue(method = "handleExplosion",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRandom()Lnet/minecraft/util/RandomSource;"))
	private RandomSource mite$r196ScratchRandom(RandomSource original) {
		// 只为截断客户端 RNG 消费：返回值在本 mixin 的 redirect 里被丢弃。
		return RandomSource.create(0L);
	}

	@Redirect(method = "handleExplosion",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/client/multiplayer/ClientLevel;playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V"))
	private void mite$r196ExplosionSoundPitch(ClientLevel level, double x, double y, double z, SoundEvent sound,
			SoundSource source, float volume, float pitch, boolean distanceDelay) {
		float canonical = R196ExplosionPitchPayload.takePendingPitch(x, y, z);
		level.playLocalSound(x, y, z, sound, source, volume, Float.isNaN(canonical) ? pitch : canonical, distanceDelay);
	}
}