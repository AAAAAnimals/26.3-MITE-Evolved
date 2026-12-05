package com.mite.mixin;

import com.mite.content.MiteAchievementGrant;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #38：R196 拾取授予（canonical {@code ItemEntity.b_(uf):528-572}，`ss`）。
 *
 * <p>挂在现代 {@code ItemEntity.playerTouch} 的 {@code player.onItemPickup(this)} 调用前——该点恰为
 * 「拾取成功（{@code player.getInventory().add} 返回真、已 {@code player.take}）」之后。
 */
@Mixin(ItemEntity.class)
public abstract class MiteAchievementPickupMixin {
	@Inject(method = "playerTouch", at = @At(value = "INVOKE",
			target = "onItemPickup(Lnet/minecraft/world/entity/item/ItemEntity;)V"))
	private void mite$achievementPickup(Player player, CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer) {
			MiteAchievementGrant.onPickup(serverPlayer, ((ItemEntity) (Object) this).getItem());
		}
	}
}
