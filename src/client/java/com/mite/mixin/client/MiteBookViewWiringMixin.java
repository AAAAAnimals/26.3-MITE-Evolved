package com.mite.mixin.client;

import com.mite.client.MiteBookViewScreen;

import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundOpenBookPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-265 · RS-033：阅读书籍时改用 {@link MiteBookViewScreen}（R196 版式），替代现代 {@code BookViewScreen}。
 *
 * <p>入口唯一：{@code ClientPacketListener.handleOpenBook(ClientboundOpenBookPacket)}（26.3 源码 2102-2108）——
 * {@code BookAccess.fromItem(held)} 后 {@code setScreen(new BookViewScreen(bookAccess))}。这里在 HEAD 处走同一路径
 * 建 access，改用 R196 版式屏并取消原实现。写作/签署两态见报告 §2 的登记项（本轮不替换）。
 */
@Mixin(ClientPacketListener.class)
public abstract class MiteBookViewWiringMixin {
	@Inject(method = "handleOpenBook", at = @At("HEAD"), cancellable = true)
	private void mite$r196OpenBook(ClientboundOpenBookPacket packet, CallbackInfo ci) {
		ClientPacketListener self = (ClientPacketListener) (Object) this;
		net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();

		if (minecraft.player == null) {
			return;
		}

		InteractionHand hand = packet.hand();
		ItemStack held = minecraft.player.getItemInHand(hand);
		BookViewScreen.BookAccess access = BookViewScreen.BookAccess.fromItem(held);

		if (access != null) {
			minecraft.gui.setScreen(new MiteBookViewScreen(access));
			ci.cancel();
		}
	}
}
