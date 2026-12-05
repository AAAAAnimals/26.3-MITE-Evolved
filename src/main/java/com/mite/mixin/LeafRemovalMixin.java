package com.mite.mixin;

import com.mite.content.MiteLeafDecay;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public class LeafRemovalMixin {
	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void mite$mark(BlockPos pos, BlockState replacement, int flags, CallbackInfoReturnable<BlockState> cir) {
		BlockState previous = cir.getReturnValue();
		if (previous == null || previous.getBlock() == replacement.getBlock()) return;
		if (((LevelChunk)(Object)this).getLevel() instanceof ServerLevel level)
			MiteLeafDecay.removed(level, pos, previous);
	}
}
