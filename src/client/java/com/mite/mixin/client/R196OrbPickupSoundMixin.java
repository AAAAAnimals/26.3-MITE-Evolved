package com.mite.mixin.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 **只有一处**经验音效（{@code uf.addExperience:1785-1796}，服务端播）⇒ 取消现代客户端在拾取经验球时
 * 自播的那条 orb 音（{@code ClientPacketListener.handleTakeItemEntity:964-975}），避免**双播**。
 *
 * <p>现代那条的卷 0.1 与 R196 相近但音高公式不同（{@code (r-r)*0.35F+0.9F} vs R196 {@code 0.5F*((r-r)*0.7F+1.8F)}）、
 * 且用**客户端** RNG（R196 用玩家实体 RNG）⇒ 必须让 R196 那条成为唯一来源。
 */
@Mixin(ClientPacketListener.class)
public abstract class R196OrbPickupSoundMixin {
	@Redirect(method = "handleTakeItemEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/ClientLevel;playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V"))
	private void mite$skipModernOrbPickupSound(ClientLevel level, double x, double y, double z, SoundEvent sound,
			SoundSource source, float volume, float pitch, boolean distanceDelay) {
		if (sound == SoundEvents.EXPERIENCE_ORB_PICKUP) {
			return; // R196：该音由服务端 addExperience 统一播放（R196XpSoundMixin）
		}

		level.playLocalSound(x, y, z, sound, source, volume, pitch, distanceDelay);
	}
}
