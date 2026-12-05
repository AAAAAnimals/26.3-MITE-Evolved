package com.mite.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 无配方书（2026-11-12 用户指示“从根源删除小绿书”）：物品栏 / 工作台 / 熔炉类界面不再创建绿书按钮，
 * 也不把 RecipeBookComponent 注册为可交互子组件。配合 {@code R196RecipeBookClosedMixin}（isOpen 恒 false）
 * ⇒ 面板永不可见、leftPos 恒居中（RecipeBookComponent.updateScreenPosition 不可见分支）。
 */
@Mixin(AbstractRecipeBookScreen.class)
public abstract class R196NoRecipeBookScreenMixin {
	@Inject(method = "initButton", at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$noRecipeBookButton(CallbackInfo ci) {
		ci.cancel();
	}
}
