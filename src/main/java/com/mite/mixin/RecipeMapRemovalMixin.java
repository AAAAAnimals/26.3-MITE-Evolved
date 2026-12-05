package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.MiteRecipeRemoval;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

import net.minecraft.core.Holder;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Filters rusted iron before indexing; retains the existing vanilla by-type filter. */
@Mixin(RecipeMap.class)
public class RecipeMapRemovalMixin {
	@ModifyExpressionValue(method = "create", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/core/HolderLookup;listElements()Ljava/util/stream/Stream;"))
	private static Stream<Holder.Reference<Recipe<?>>> mite$filterRustedIronBeforeIndexing(
			Stream<Holder.Reference<Recipe<?>>> recipes) {
		return recipes.filter(recipe -> !MiteRecipeRemoval.isRustedIronRecipe(recipe.key().identifier()));
	}
	@Inject(method = "byType", at = @At("RETURN"), cancellable = true)
	private void mite$filterRemovedRecipes(RecipeType<?> type, CallbackInfoReturnable<Collection<?>> cir) {
		Collection<?> original = cir.getReturnValue();

		if (original == null || original.isEmpty()) {
			return;
		}

		List<Object> filtered = new ArrayList<>(original.size());
		boolean changed = false;

		for (Object entry : original) {
			if (MiteRecipeRemoval.isRemovedRecipe((RecipeHolder<?>) entry)) {
				changed = true;
				continue;
			}

			filtered.add(entry);
		}

		if (changed) {
			cir.setReturnValue(filtered);
		}
	}
}
