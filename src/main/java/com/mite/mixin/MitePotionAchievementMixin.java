package com.mite.mixin;

import com.mite.content.MiteAchievementGrant;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #38：R196 酿造取走授予（canonical {@code vh.a(uf, ye):20-26}：`yc.bu` 药水（subtype&gt;0）→ {@code kp.A}(21)）。
 */
@Mixin(targets = "net.minecraft.world.inventory.BrewingStandMenu$PotionSlot")
public abstract class MitePotionAchievementMixin {
	@Inject(method = "onTake", at = @At("HEAD"))
	private void mite$potionAchievement(Player player, ItemStack carried, CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer) {
			MiteAchievementGrant.onPotionTaken(serverPlayer, carried);
		}
	}
}
