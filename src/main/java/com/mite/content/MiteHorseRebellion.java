package com.mite.content;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Donkey;
import net.minecraft.world.entity.animal.equine.Mule;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.equine.ZombieHorse;

/**
 * R196 马的「拒食/拒骑」音效分支。
 *
 * <p>canonical {@code rs.java:538-543}（{@code cp()}）：
 * <pre>
 * int var1 = this.bT();                       // 变体 0 马 / 1 驴 / 2 骡 / 3 僵尸马 / 4 骷髅马
 * return var1 != 3 &amp;&amp; var1 != 4
 *     ? (var1 != 1 &amp;&amp; var1 != 2 ? "mob.horse.angry" : "mob.horse.donkey.angry")
 *     : null;
 * </pre>
 * 调用点 {@code rs.java:1036-1044}（{@code cD()}）先做 {@code ay <= 0 &amp;&amp; !has_decided_to_flee}
 * 门再 {@code makeSound(...)}；音量为 1.0、音高默认（{@code Entity.makeSound} 走默认 1.0/1.0）。
 */
public final class MiteHorseRebellion {

	private MiteHorseRebellion() {
	}

	/** canonical {@code rs.java:1036-1044}：带 {@code ay <= 0} 门的拒食音。 */
	public static void playRebellionSound(AbstractHorse horse) {
		SoundEvent event = rebellionSound(horse);
		if (event == null) {
			return;
		}
		horse.level().playSound(null, horse.blockPosition(), event, SoundSource.NEUTRAL, 1.0F, 1.0F);
		horse.setEating(false);
	}

	/** canonical {@code rs.java:538-543} 的变体→音效映射；僵尸/骷髅马返回 null。 */
	public static SoundEvent rebellionSound(AbstractHorse horse) {
		if (horse instanceof ZombieHorse || horse instanceof SkeletonHorse) {
			return null;
		}
		if (horse instanceof Donkey || horse instanceof Mule) {
			return SoundEvents.DONKEY_ANGRY;
		}
		return SoundEvents.HORSE_ANGRY;
	}
}
