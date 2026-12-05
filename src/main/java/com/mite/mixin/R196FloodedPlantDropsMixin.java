package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.WaterFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** apd supplies a flooded cause; aqv and aqq yield no drops for that cause. */
@Mixin(WaterFluid.class)
public class R196FloodedPlantDropsMixin {
	@Inject(method = "beforeDestroyingBlock", at = @At("HEAD"), cancellable = true)
	private void mite$skipFloodedPlantDrops(LevelAccessor level, BlockPos pos, BlockState state, CallbackInfo ci) {
		if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN)
				|| state.is(Blocks.PUMPKIN_STEM) || state.is(Blocks.ATTACHED_PUMPKIN_STEM)
				|| state.is(Blocks.MELON_STEM) || state.is(Blocks.ATTACHED_MELON_STEM)) {
			ci.cancel();
		}
		// anr crops already use the non-player path; apt potatoes can still yield a poisonous potato.
	}
}
