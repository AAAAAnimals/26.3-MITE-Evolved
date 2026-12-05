package com.mite.mixin;

import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 arf:5, akc:63,340-342 and uf:887-893: a snow layer has no tool requirement. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class R196SnowLayerHarvestMixin {
	@Inject(method = "requiresCorrectToolForDrops", at = @At("HEAD"), cancellable = true)
	private void mite$snowLayerDoesNotRequireTool(CallbackInfoReturnable<Boolean> cir) {
		if (((BlockBehaviour.BlockStateBase) (Object) this).getBlock() instanceof SnowLayerBlock) {
			cir.setReturnValue(false);
		}
	}
}
