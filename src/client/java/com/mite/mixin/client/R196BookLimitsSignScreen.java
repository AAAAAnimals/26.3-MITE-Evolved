package com.mite.mixin.client;

import net.minecraft.client.gui.screens.inventory.BookSignScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * canonical R196 书与笔标题上限 <b>16</b> 字符（{@code blt}）。
 * 现代 {@code BookSignScreen.java:49} 为 15，这里改回 16。
 */
@Mixin(BookSignScreen.class)
public class R196BookLimitsSignScreen {
	/** {@code BookSignScreen.java:49} 标题上限 15 → 16。 */
	@ModifyArg(method = "init", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/EditBox;setMaxLength(I)V"))
	private int mite$titleLimit16(int original) {
		return 16;
	}

	/** Only the signing screen's owned title-box allocation uses canonical key filtering. */
	@org.spongepowered.asm.mixin.injection.Redirect(method = "init",
			at = @At(value = "NEW", target = "net/minecraft/client/gui/components/EditBox"), require = 1, allow = 1)
	private net.minecraft.client.gui.components.EditBox mite$titleInput(net.minecraft.client.gui.Font font,
			int x, int y, int width, int height, net.minecraft.network.chat.Component narration) {
		return new com.mite.client.gui.R196BookTitleEditBox(font, x, y, width, height, narration);
	}

	/** canonical axf:96-128: normalize the shared page list before the signing packet copies it. */
	@ModifyArg(method = "saveChanges", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/game/ServerboundEditBookPacket;<init>(ILjava/util/List;Ljava/util/Optional;)V"),
			index = 1, require = 1, allow = 1)
	private java.util.List<String> mite$trimSigningEmptyTail(java.util.List<String> pages) {
		while (pages.size() > 1 && pages.getLast().isEmpty()) {
			pages.removeLast();
		}
		return pages;
	}
}
