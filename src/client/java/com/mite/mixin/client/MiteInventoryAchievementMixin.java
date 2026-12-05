package com.mite.mixin.client;

import com.mite.content.MiteAchievement;
import com.mite.content.MiteAchievementStatPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.InventoryMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 打开背包授予 {@code kp.f}(openInventory)（工单 #38）。
 *
 * <p>canonical {@code axv:12-13}（玩家背包 GUI）与 {@code axm:26-27}（创造模式背包 GUI）：
 * {@code par1EntityPlayer.a(kp.f, 1); par1EntityPlayer.incrementStatForThisWorldFromClient(kp.f);}
 * —— 客户端加 stat 并上报服务端。现代两类背包界面均以 {@code InventoryMenu} 为菜单，故以
 * {@link InventoryMenu} 为门（等价 canonical 的两处 GUI）。
 */
@Mixin(AbstractContainerScreen.class)
public abstract class MiteInventoryAchievementMixin {
	@Inject(method = "init", at = @At("TAIL"))
	private void mite$grantOpenInventoryAchievement(CallbackInfo ci) {
		AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;

		if (!(self.getMenu() instanceof InventoryMenu)) {
			return;
		}

		if (ClientPlayNetworking.canSend(MiteAchievementStatPayload.TYPE)) {
			ClientPlayNetworking.send(new MiteAchievementStatPayload(MiteAchievement.OPEN_INVENTORY_STAT_ID));
		}
	}
}
