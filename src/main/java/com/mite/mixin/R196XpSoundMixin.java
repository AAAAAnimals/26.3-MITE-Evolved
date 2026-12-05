package com.mite.mixin;

import com.mite.content.MiteXpSounds;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * canonical {@code uf.addExperience:1785-1796} 的**音效**：
 *
 * <pre>
 * if (amount &lt; 0)      { if (!suppress_sound) play "imported.random.level_drain"（1.0F / 1.0F） }
 * else if (amount &gt; 0) { this.p(amount); if (!suppress_sound) play "random.orb" 0.1F,
 *                         pitch = 0.5F * ((nextFloat() - nextFloat()) * 0.7F + 1.8F) }   // **两次** player RNG
 * </pre>
 *
 * <p>注入在 HEAD（= canonical 中「先播音、后计点/改等级」的顺序）。现代 {@code giveExperiencePoints} **不播音**
 * （原版 orb 音由客户端 {@code ClientPacketListener.handleTakeItemEntity} 在拾取时自己播）⇒ 由本 mixin 统一到
 * R196 规则，并配合 {@code R196OrbPickupSoundMixin} 取消现代那条，避免**双播**。
 *
 * <p>随机顺序：正量路径必消费 **2 次** {@code player.getRandom()}（服务端实体 RNG，等价 canonical {@code ab}）；
 * 静音/零量/客户端路径**不消费**。
 */
@Mixin(Player.class)
public abstract class R196XpSoundMixin {
	@Inject(method = "giveExperiencePoints", at = @At("HEAD"))
	private void mite$r196XpSound(int amount, CallbackInfo ci) {
		Player self = (Player) (Object) this;

		if (amount == 0 || self.level().isClientSide() || MiteXpSounds.soundSuppressed()) {
			return;
		}

		if (amount > 0) {
			self.level().playSound(null, self.getX(), self.getY(), self.getZ(),
					SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.1F,
					0.5F * ((self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.7F + 1.8F));
		} else {
			self.level().playSound(null, self.getX(), self.getY(), self.getZ(),
					MiteXpSounds.LEVEL_DRAIN, SoundSource.PLAYERS, 1.0F, 1.0F);
		}
	}
}
