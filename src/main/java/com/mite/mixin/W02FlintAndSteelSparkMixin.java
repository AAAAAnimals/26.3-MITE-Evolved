package com.mite.mixin;

import com.mite.content.W02FlintAndSteelInteraction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** xw.onItemRightClick:66-98; xs:26 deliberately continues placing normal FIRE. */
@Mixin(FlintAndSteelItem.class)
public abstract class W02FlintAndSteelSparkMixin {
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void mite$r196Spark(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		cir.setReturnValue(W02FlintAndSteelInteraction.useOn(context));
	}
}
