package com.mite.mixin;

import com.mite.content.MiteContentRemoval;
import net.minecraft.world.item.ItemStack;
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
		// R196 yc.au + ol:14-25: one painting item, art selected on placement.
		if (stack.is(net.minecraft.world.item.Items.PAINTING)
				&& stack.has(net.minecraft.core.component.DataComponents.PAINTING_VARIANT)) ci.cancel();
	}
}
