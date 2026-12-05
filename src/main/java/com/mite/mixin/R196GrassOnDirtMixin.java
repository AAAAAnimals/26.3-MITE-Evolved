package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 aqv.onBlockAdded: both grass and fern convert plain dirt underneath. */
@Mixin(BlockBehaviour.class)
public class R196GrassOnDirtMixin {
	@Inject(method = "onPlace", at = @At("TAIL"))
	private void mite$growGrassBlock(BlockState state, Level level, BlockPos pos, BlockState oldState,
			boolean movedByPiston, CallbackInfo ci) {
		if (!(level instanceof ServerLevel) || oldState.is(state.getBlock())
				|| (!state.is(Blocks.SHORT_GRASS) && !state.is(Blocks.FERN))) return;
		BlockPos below = pos.below();
		if (level.getBlockState(below).is(Blocks.DIRT)) {
			level.setBlockAndUpdate(below, Blocks.GRASS_BLOCK.defaultBlockState());
		}
	}
}
