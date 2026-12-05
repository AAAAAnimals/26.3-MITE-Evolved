package com.mite.mixin;

import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 rq.isFoodItem():145-148: only wheat seeds. */
@Mixin(Chicken.class)
public class ChickenFoodMixin {
	@Inject(method = "isFood", at = @At("HEAD"), cancellable = true)
	private void mite$exactChickenFood(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(stack.is(Items.WHEAT_SEEDS));
	}
}
