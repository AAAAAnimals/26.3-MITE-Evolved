package com.mite.mixin.client;

import net.minecraft.client.gui.screens.inventory.BookEditScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * canonical R196 {@code axf.b(String)}：字符数严格小于256，含光标的文本高度不超过118。
 * 现代字符上限含上界，故设置255；9像素行高下最多13行（117像素）。
 * 既有全书50页上限保持。
 */
@Mixin(BookEditScreen.class)
public class R196BookLimitsEditScreen {
	/** {@code axf.java:275-276}：原典长度严格小于256。 */
	@ModifyArg(method = "init", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/MultiLineEditBox;setCharacterLimit(I)V"))
	private int mite$pageCharLimit255(int original) {
		return 255;
	}

	/** {@code axf.java:275-276}：13行117像素允许，14行126像素拒绝。 */
	@ModifyArg(method = "init", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/MultiLineEditBox;setLineLimit(I)V"),
			index = 0, require = 1, allow = 1)
	private int mite$pageLineLimit13(int original) {
		return 13;
	}

	/**
	 * {@code BookEditScreen.java:182-183} 26.3 的加页方法是 {@code appendPageToBook()}，页数上限字面量仍是
	 * {@code 100} ⇒ 按 R196 改成 50 页。
	 */
	@ModifyConstant(method = "appendPageToBook", constant = @Constant(intValue = 100), require = 1)
	private int mite$pageCountLimit50(int original) {
		return 50;
	}
}
