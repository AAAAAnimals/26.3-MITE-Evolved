package com.mite.mixin;

import com.mite.content.MiteAchievementGrant;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #38：R196 护甲穿戴授予（canonical {@code uf.checkForArmorAchievements:206-248}，逐 tick 调用）。
 *
 * <p>挂在现代 {@code Player.tick} TAIL（服务端玩家；端口 {@code ServerPlayer} 继承）。
 * <b>登记</b>：R196 该检查的调用点未逐行核对（端口以逐 tick 等价）。
 */
@Mixin(Player.class)
public abstract class MiteArmorAchievementMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$armorAchievements(CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer serverPlayer) {
			MiteAchievementGrant.checkArmorAchievements(serverPlayer);
			MiteAchievementGrant.checkExplorer(serverPlayer);
			// clearRailOriginIfUnmounted 已由 W07 移到 ServerPlayer.checkMovementStatistics(ServerPlayer.java:1489)
			// 的 TAIL 注入（canonical uf:470-476＝「移动统计入口无载具即清原点」，riding 走 checkRidingStatistics:1539
			// 与本路径互斥）；本 mixin 在 Player.tick 每 tick 无条件清会与归位语义冲突，故移除该行。
			MiteAchievementGrant.checkSeaworthy(serverPlayer);
		}
	}
}
