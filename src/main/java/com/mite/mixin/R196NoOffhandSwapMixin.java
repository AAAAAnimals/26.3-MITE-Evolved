package com.mite.mixin;

import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40 派发「主副手（offhand）禁用」·**服务端硬门（键位通路）**：R196 无副手 ⇒ 现代
 * {@code SWAP_ITEM_WITH_OFFHAND}（F 键，客户端 {@code Minecraft:2038-2042} 发此包）**整体忽略**。
 *
 * <p>现代 {@code ServerGamePacketListenerImpl.handlePlayerAction:1338} 的
 * {@code case SWAP_ITEM_WITH_OFFHAND:}（{@code :1361-1369}`）会交换主副手 ⇒ 本 mixin 在该方法 HEAD 处对该 action
 * 直接 cancel（R196 无此操作；副手本就恒空，若不拦截还会把（空）副手写回主手而丢失主手物品）。
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class R196NoOffhandSwapMixin {
	@Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoSwapOffhand(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
		if (packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND) {
			ci.cancel();
		}
	}
}
