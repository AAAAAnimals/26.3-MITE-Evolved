package com.mite.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.FireworkRocketRecipe;
import net.minecraft.world.item.crafting.Ingredient;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 zz.java:55-73: only the presence of a star creates the Fireworks tag. */
@Mixin(FireworkRocketRecipe.class)
public abstract class R196FireworkRocketRecipeMixin {
	@Shadow @Final private Ingredient star;

	@Inject(
			method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;)Lnet/minecraft/world/item/ItemStack;",
			at = @At("RETURN"),
			require = 1,
			allow = 1
	)
	private void mite$r196StarFreeFlight(CraftingInput input, CallbackInfoReturnable<ItemStack> cir) {
		for (int slot = 0; slot < input.size(); slot++) {
			ItemStack stack = input.getItem(slot);
			if (!stack.isEmpty() && this.star.test(stack)) {
				// A bare star still creates Flight in R196; explosion-list emptiness is irrelevant.
				return;
			}
		}

		ItemStack result = cir.getReturnValue();
		if (!result.isEmpty()) {
			// Items.FIREWORK_ROCKET has prototype Fireworks(1, []): explicit removal is required.
			result.remove(DataComponents.FIREWORKS);
		}
	}
}
