package com.mite.mixin.client;

import com.mite.client.R196Glint;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The armor foil TextureMat is per entity, not per render type. */
@Mixin(RenderType.class)
abstract class R196ArmorGlintBatchMixin {
	@Inject(method = "canConsolidateConsecutiveGeometry", at = @At("HEAD"), cancellable = true)
	private void mite$keepArmorFoilPhasesSeparate(CallbackInfoReturnable<Boolean> cir) {
		if (R196Glint.isArmor((RenderType)(Object)this)) cir.setReturnValue(false);
	}
}
