package com.mite.mixin;

import com.mite.content.MiteSounds;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Witch;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 女巫音（canonical {@code tv} = EntityWitch）：
 * <pre>
 * tv:58-61  r()  { return null; }                     // **环境音 = 无**（原版 WITCH_AMBIENT 是多余的）
 * tv:63-66  aO() { return "imported.mob.witch.hurt"; }
 * tv:68-71  aP() { return "imported.mob.witch.death"; }
 * </pre>
 * 音量见 {@link R196WitchVolumeMixin}（{@code tv:86-88} 非 cackle 音为 {@code 0.2F}；cackle 为 {@code 0.6F}）。
 * cackle（{@code tv:73-84} 的**远距音**）**已接**：本类 `implements MiteLongDistanceSound` + 下方
 * {@link #mite$getLongDistanceSound()}（chance 0.3/0.1/0.0；音量 {@code 0.6F}，canonical {@code tv:86-89}），
 * 经 {@code og:165-173} 的 16/64 格分流机制承载（{@code MiteLongDistanceSound}）。
 *
 * <p>注入目标已 {@code javap} 自证：{@code net.minecraft.world.entity.monster.Witch}
 * {@code getAmbientSound()}/{@code getHurtSound(DamageSource)}/{@code getDeathSound()} —— 三者均**由 Witch 自身声明**。
 * 新增 mixin ⇒ 已登记启动期实测欠账。**未游戏验证。**
 */
@Mixin(Witch.class)
public class R196WitchSoundMixin implements com.mite.content.MiteLongDistanceSound {
	@Inject(method = "getAmbientSound", at = @At("HEAD"), cancellable = true)
	private void mite$silentAmbient(CallbackInfoReturnable<SoundEvent> cir) {
		// canonical tv:58-61 r() = null ⇒ R196 女巫没有环境音。
		cir.setReturnValue(null);
	}

	/**
	 * canonical {@code tv:72-84}（女巫 `getLongDistanceLivingSound()`）：`chance = 0.3F`（攻击目标为玩家）
	 * / `0.1F`（夜间）/ `0.0F`（白天）⇒ `nextFloat() < chance ? "imported.mob.witch.cackle" : null`；
	 * 音量 {@code tv:86-89} = cackle **0.6F**；音高 {@code of:1524-1526}。
	 */
	@Override
	public com.mite.content.MiteLongDistanceSound.Sound mite$getLongDistanceSound() {
		net.minecraft.world.entity.monster.Witch self = (net.minecraft.world.entity.monster.Witch) (Object) this;
		float chance;

		if (self.getTarget() instanceof net.minecraft.world.entity.player.Player) {
			chance = 0.3F;
		} else if (!com.mite.content.MiteMoon.isDaytime(self.level())) {
			chance = 0.1F;
		} else {
			chance = 0.0F;
		}

		if (self.getRandom().nextFloat() >= chance) {
			return null;
		}

		float pitch = (self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.2F + 1.0F;
		return new com.mite.content.MiteLongDistanceSound.Sound(com.mite.content.MiteSounds.MOB_WITCH_CACKLE, 0.6F,
				pitch);
	}

	@Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
	private void mite$witchHurtSound(DamageSource source, CallbackInfoReturnable<SoundEvent> cir) {
		cir.setReturnValue(MiteSounds.MOB_WITCH_HURT);
	}

	@Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
	private void mite$witchDeathSound(CallbackInfoReturnable<SoundEvent> cir) {
		cir.setReturnValue(MiteSounds.MOB_WITCH_DEATH);
	}
}
