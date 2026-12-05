package com.mite.mixin;

import com.mite.content.MiteCactusKillData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ang.l clears supporting sand metadata when the bottom cactus is removed. */
@Mixin(LevelChunk.class)
public class CactusKillClearMixin {
	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void mite$clearCounter(BlockPos pos, BlockState replacement, int flags,
			CallbackInfoReturnable<BlockState> cir) {
		BlockState previous = cir.getReturnValue();
		if (previous == null || previous.getBlock() == replacement.getBlock()) return;
		if (((LevelChunk)(Object)this).getLevel() instanceof ServerLevel server) {
			MiteCactusKillData data = server.getDataStorage().get(MiteCactusKillData.TYPE);
			if (data == null) return;
			if (previous.is(Blocks.SAND)) data.set(pos, 0);
			if (previous.is(Blocks.CACTUS) && server.getBlockState(pos.below()).is(Blocks.SAND)) {
				data.set(pos.below(), 0);
			}
		}
	}
}
