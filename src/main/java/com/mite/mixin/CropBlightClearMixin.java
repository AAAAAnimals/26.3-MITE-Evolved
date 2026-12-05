package com.mite.mixin;

import com.mite.content.MiteCropBlight;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** anr metadata lifetime: replacing a crop discards blight even with no neighbor-update flag. */
@Mixin(LevelChunk.class)
public class CropBlightClearMixin {
	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void mite$clearReplacedCrop(BlockPos pos, BlockState replacement, int flags,
			CallbackInfoReturnable<BlockState> cir) {
		BlockState previous = cir.getReturnValue();
		if (previous == null || previous.getBlock() == replacement.getBlock()) return;
		if (!(previous.getBlock() instanceof CropBlock) && !(previous.getBlock() instanceof StemBlock)) return;
		if (((LevelChunk)(Object)this).getLevel() instanceof ServerLevel server) {
			MiteCropBlight data = server.getDataStorage().get(MiteCropBlight.TYPE);
			if (data != null && data.isBlighted(pos)) data.setBlighted(pos, false);
		}
	}
}
