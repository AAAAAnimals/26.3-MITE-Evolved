package com.mite.mixin;

import net.minecraft.stats.RecipeBook;
import net.minecraft.world.inventory.RecipeBookType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 无配方书：两端（ServerRecipeBook / ClientRecipeBook）配方书永远处于关闭状态 ⇒ RecipeBookComponent 永不可见。 */
@Mixin(RecipeBook.class)
public abstract class R196RecipeBookClosedMixin {
	@Inject(method = "isOpen", at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$alwaysClosed(RecipeBookType type, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false);
	}
}
