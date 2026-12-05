package com.mite.mixin;

import com.mite.content.MiteSugarCaneGrowth;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** aqe metadata is invalid after any sugar-cane block identity replacement. */
@Mixin(LevelChunk.class)
public class SugarCaneStateClearMixin {
	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void mite$clearReplacedState(BlockPos pos, BlockState replacement, int flags,
			CallbackInfoReturnable<BlockState> cir) {
		BlockState previous = cir.getReturnValue();
		if (previous == null || previous.getBlock() == replacement.getBlock()
				|| !(previous.getBlock() instanceof SugarCaneBlock)) return;
		if (((LevelChunk)(Object)this).getLevel() instanceof ServerLevel level) {
			MiteSugarCaneGrowth data = level.getDataStorage().get(MiteSugarCaneGrowth.TYPE);
			if (data != null) data.clear(pos);
		}
	}
}
