package com.mite.mixin;

import com.mite.content.MiteContentRemoval;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Filters logically removed items after their 26.3 holder/components are safely bound. */
@Mixin(targets = "net.minecraft.world.item.CreativeModeTab$ItemDisplayBuilder")
public abstract class CreativeModeTabItemDisplayBuilderMixin {
	@Inject(method = "accept(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/CreativeModeTab$TabVisibility;)V", at = @At("HEAD"), cancellable = true)
	private void mite$filterRemovedItem(ItemStack stack, @Coerce Object visibility, CallbackInfo ci) {
		if (MiteContentRemoval.isRemovedItem(stack)) ci.cancel();
		// 26.3 enumerates the entire potion registry before Fabric's tab callbacks.
		// MiteCreativeTabStacks supplies the R196 bottles with their brewing subtype.
		if (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION)) {
			var contents = stack.get(DataComponents.POTION_CONTENTS);
			if (contents != null && contents.customEffects().isEmpty() && contents.customName().isEmpty()
					&& !stack.has(DataComponents.CUSTOM_DATA)
					&& contents.potion().flatMap(holder -> holder.unwrapKey())
							.filter(key -> key.identifier().getNamespace().equals("minecraft")).isPresent()) {
				ci.cancel();
			}
		}
		// R196 yc.au + ol:14-25: one painting item, art selected on placement.
		if (stack.is(net.minecraft.world.item.Items.PAINTING)
				&& stack.has(net.minecraft.core.component.DataComponents.PAINTING_VARIANT)) ci.cancel();
	}
}
