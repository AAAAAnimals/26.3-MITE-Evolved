package com.mite.mixin;

import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 跨维度（含符文门）传送后，强制把经验与饥饿/生命重推给客户端。
 *
 * <p>canonical R196 {@code jv.java:971-976}（{@code travelInsideDimension}）在落地后调用
 * {@code ka.java:1050-1065} 的 {@code sendExperience/sendFood}：客户端 HUD 的
 * {@code last_experience} / {@code bP} / {@code last_nutrition} 必须立刻刷新，否则玩家在
 * 新维度看到旧的经验条与饥饿条（甚至凭空“回饱”）。26.3 的 {@code ServerPlayer.teleport}
 * 只发 {@code ClientboundRespawnPacket}，不带这两个包。
 *
 * <p>守卫：只在维度真的变化时补发，同维度 {@code teleport} 不影响。
 */
@Mixin(ServerPlayer.class)
public abstract class MiteServerPlayerRuneResyncMixin {

	@Unique
	private ResourceKey<Level> mite$dimensionBeforeTravel;

	@Inject(method = "teleport", at = @At("HEAD"))
	private void mite$captureDimension(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> cir) {
		this.mite$dimensionBeforeTravel = ((ServerPlayer) (Object) this).level().dimension();
	}

	@Inject(method = "teleport", at = @At("RETURN"))
	private void mite$resyncExperienceAndFood(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		if (cir.getReturnValue() == null) {
			return;
		}
		if (this.mite$dimensionBeforeTravel == null
				|| this.mite$dimensionBeforeTravel.equals(self.level().dimension())) {
			return;
		}
		self.connection.send(new ClientboundSetExperiencePacket(self.experienceProgress, self.totalExperience, self.experienceLevel));
		self.connection.send(new ClientboundSetHealthPacket(self.getHealth(), self.getFoodData().getFoodLevel(), self.getFoodData().getSaturationLevel()));
	}
}
