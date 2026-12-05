package com.mite.mixin;

import com.mite.content.MiteAchievementGrant;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 工单 #38：R196 维度切换授予（canonical {@code jv.b(int):978-1009}）。
 *
 * <pre>
 * ar==1 &amp;&amp; par1==1 → kp.C(theEnd2,23)；ar==0 &amp;&amp; par1==1 → kp.B(theEnd,22)；否则 → kp.x(portal,18)。
 * </pre>
 * 端口以现代 {@code ServerPlayer.changeDimension(TeleportTransition)} 的「原维度 → 目标维度」表达
 * （{@code ar}=原维度、{@code par1}=目标维度；End 判定用 {@code Level.END}）。
 */
@Mixin(ServerPlayer.class)
public abstract class MiteDimensionAchievementMixin {
	/** HEAD 时记录原维度（RETURN 时 {@code self.level()} 已是新维度，无法再判断是否换维度）。 */
	@Unique private net.minecraft.resources.ResourceKey<Level> mite$oldDimension;

	@Inject(method = "teleport", at = @At("HEAD"))
	private void mite$dimensionAchievement(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		this.mite$oldDimension = self.level().dimension();
		// jv.b(int) is dimension travel; ka:1050-1065 same-dimension runegates award only kp.runegate.
		if (!self.level().dimension().equals(transition.newLevel().dimension())) {
			MiteAchievementGrant.onDimensionChange(self, self.level().dimension(),
					transition.newLevel().dimension());
		}

		// R196 hn:391 / jv.syncClientPlayer:1473：维度切换后重发村庄解锁位（仅实际换维度时）。
		if (!self.level().dimension().equals(transition.newLevel().dimension())) {
			com.mite.content.MiteWorldInfoData.of(transition.newLevel()).syncTo(self);
		}
	}

	/**
	 * **跨维度权威生存快照重发（端口适配，登记）**：R196 客户端/服务端共用同源数据，无此包。
	 *
	 * <p>现代 {@code ServerPlayer.teleport:1139-1196}：同维度走 {@code :1155-1160} 提前返回（不替换客户端玩家）；
	 * 换维度时 {@code :1164} 发 {@code ClientboundRespawnPacket} ⇒ 客户端**新建并替换 LocalPlayer**，
	 * 而 {@code :1191-1193} 只清原版 {@code lastSentExp/Health/Food}。端口 {@code MiteStatsSync} 的
	 * 「仅变化时发送」快照门会阻止重发 ⇒ 新客户端 {@code nutritionLimit} 停在默认 6 直到下次变化。
	 *
	 * <p>故在**成功换维度**的 RETURN（即 Respawn 包之后）强制全量重发一次：{@code send} 按当前服务端状态重建快照，
	 * **非**旧缓存重放；死亡重生另有 {@code restoreFrom} → {@code clear} → 下一 tick 自然重发。
	 */
	@Inject(method = "teleport", at = @At("RETURN"))
	private void mite$resendStatsAfterDimensionChange(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;

		if (cir.getReturnValue() != null && this.mite$oldDimension != null
				&& !this.mite$oldDimension.equals(self.level().dimension())) {
			com.mite.content.MiteStatsSync.send(self);
		}
	}
}
