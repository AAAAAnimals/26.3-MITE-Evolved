package com.mite.mixin;

import com.mite.content.MiteStartingBlockHardness;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public class StartingBlockHardnessMixin {
	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void mite$hardness(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
		BlockState state = (BlockState)(Object)this;
		cir.setReturnValue(MiteStartingBlockHardness.of(state, cir.getReturnValueF()));
	}
}
