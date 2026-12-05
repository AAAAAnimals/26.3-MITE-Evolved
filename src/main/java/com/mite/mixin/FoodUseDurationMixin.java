package com.mite.mixin;

import com.mite.food.MiteFoodValues;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** xx.d_ / ItemBowl.d_均32tick，现代干海带式快食用不能决定原食物时长。 */
@Mixin(ItemStack.class)
public class FoodUseDurationMixin {
	@Inject(method = "getUseDuration", at = @At("HEAD"), cancellable = true)
	private void mite$foodDuration(LivingEntity user, CallbackInfoReturnable<Integer> cir) {
		ItemStack stack = (ItemStack)(Object)this;
		if (MiteFoodValues.get(BuiltInRegistries.ITEM.getKey(stack.getItem())) != null) cir.setReturnValue(32);
	}
}
