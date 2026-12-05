package com.mite.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40 派发「主副手（offhand）禁用」·**服务端硬门（鼠标通路）**：现代把「与副手槽交换」编码为
 * `buttonNum == 40` 的槽位点击（客户端 {@code AbstractContainerScreen:359-364 checkHotbarMouseClicked}
 * 用 `keySwapOffhand.matchesMouse` ⇒ `slotClicked(slot, index, 40, ContainerInput.SWAP)`）⇒ 本 mixin 在
 * {@code AbstractContainerMenu.clicked} HEAD 处拦截 `buttonNum == 40`（R196 无副手，按钮 40 无合法用途）。
 *
 * <p>与 {@link R196NoOffhandSwapMixin}（F 键包）互补；两者共同保证副手既不被写入也不被“交换读取”。
 */
@Mixin(AbstractContainerMenu.class)
public abstract class R196NoOffhandClickMixin {
	@Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoOffhandSwapClick(int slotIndex, int buttonNum, ContainerInput containerInput, Player player,
			CallbackInfo ci) {
		if (buttonNum == 40) {
			ci.cancel();
		}
	}
}
