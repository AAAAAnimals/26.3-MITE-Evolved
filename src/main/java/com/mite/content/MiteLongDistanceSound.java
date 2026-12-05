package com.mite.content;

import net.minecraft.sounds.SoundEvent;

/**
 * R196 {@code of.getLongDistanceLivingSound()}（默认实现 {@code og.java:238-240} = {@code null}）在端口的等价接口。
 *
 * <p>R196 的消费点：{@code og.y():167-172} —— 最近**非 ghost**玩家距离 {@code <= 16.0} ⇒ `makeLivingSound()`；
 * {@code <= 64.0} ⇒ `makeLongDistanceLivingSound()`（⇒ {@code of.java:2462-2468 makeLongDistanceSound(s)}
 * = `playLongDistanceSoundAtEntity(entity, s, getSoundVolume(s)*1, getSoundPitch(s)*1)`）。
 * 全 canonical 仅 4 处覆写：`og:238`=null、`sf:132`（狼嚎）、`tv:73`（女巫 cackle）、`EntityHellhound:45`=null。
 *
 * <p>端口实现者：{@code MiteDireWolf}（狼嚎）、{@code R196WitchSoundMixin}（女巫 cackle）。
 * 返回 {@code null} = 该刻不发声（与 R196 的 {@code null} 语义一致）。
 */
public interface MiteLongDistanceSound {
	/**
	 * R196 {@code getLongDistanceLivingSound()} 的端口等价。
	 *
	 * @return 要播的远距音（含 R196 {@code getSoundVolume(String)}/{@code getSoundPitch(String)} 求得的音量/音高），
	 *         或 {@code null}（不发声）。
	 */
	Sound mite$getLongDistanceSound();

	/** 远距音的一次发声参数（音量/音高由各 mob 按 R196 的 per-sound 取值方法算出）。 */
	record Sound(SoundEvent event, float volume, float pitch) {
	}
}
