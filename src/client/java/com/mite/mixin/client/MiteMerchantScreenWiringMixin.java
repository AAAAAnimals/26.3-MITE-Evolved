package com.mite.mixin.client;

import com.mite.client.MiteMerchantScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.MerchantMenu;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-265 · RS-032：打开村民交易时用 {@link MiteMerchantScreen}（R196 176x166 单笔版式）替代现代 276 宽的
 * {@code MerchantScreen}。
 *
 * <p>现代入口只有一个：{@code MenuScreens.create(type, minecraft, containerId, title)}（26.3
 * {@code MenuScreens.java:40-48}）。在此处对 {@code MenuType.MERCHANT} 短路：按同一路径创建菜单
 * （{@code type.create(containerId, inventory)}）再装自己的屏，其余类型完全不干预。
 */
@Mixin(MenuScreens.class)
public abstract class MiteMerchantScreenWiringMixin {
	@Inject(method = "create", at = @At("HEAD"), cancellable = true)
	private static void mite$r196MerchantScreen(MenuType<?> type, Minecraft minecraft, int containerId,
			Component title, CallbackInfo ci) {
		if (type != MenuType.MERCHANT || minecraft.player == null) {
			return;
		}

		AbstractContainerMenu menu = type.create(containerId, minecraft.player.getInventory());

		if (menu instanceof MerchantMenu merchantMenu) {
			// Match MenuScreens.ScreenConstructor#fromPacket: packets dispatch by the active menu id.
			// Without this binding, merchant offers/items are ignored and the visible screen cannot trade.
			minecraft.player.containerMenu = merchantMenu;
			minecraft.gui.setScreen(new MiteMerchantScreen(merchantMenu, minecraft.player.getInventory(), title));
			ci.cancel();
		}
	}
}
