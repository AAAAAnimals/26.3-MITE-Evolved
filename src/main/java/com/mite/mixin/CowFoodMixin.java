package com.mite.mixin;

import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 rr.isFoodItem():117-120: only wheat. */
@Mixin(AbstractCow.class)
public class CowFoodMixin {
	@Inject(method = "isFood", at = @At("HEAD"), cancellable = true)
	private void mite$exactCowFood(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(stack.is(Items.WHEAT));
	}
}
