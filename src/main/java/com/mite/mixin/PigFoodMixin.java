package com.mite.mixin;

import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 ry.isFoodItem():159-176: yc.bM is carrot; aqz.ak is brown mushroom. */
@Mixin(Pig.class)
public class PigFoodMixin {
	@Inject(method = "isFood", at = @At("HEAD"), cancellable = true)
	private void mite$exactPigFood(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(stack.is(Items.CARROT) || stack.is(Items.BROWN_MUSHROOM));
	}
}
