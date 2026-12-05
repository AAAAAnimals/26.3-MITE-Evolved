package com.mite.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * O-242 · RS-013：{@code AbstractContainerScreen.leftPos/topPos} 是 {@code protected}
 * （{@code AbstractContainerScreen.java:46-47}），而 R196 的进度箭头坐标是相对 GUI 左上角的绝对偏移
 * （{@code axk:27} {@code var4 + 90, var5 + 34}），故用 accessor 取真实值（不重算 {@code (width-imageWidth)/2}，
 * 以免被 recipe book / 其它偏移改动带偏）。
 */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int mite$leftPos();

	@Accessor("topPos")
	int mite$topPos();
}
