package com.mite.mixin;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A-390：R196 apb（拉杆）覆写 blocksFluids 恒 true（apb.java:264-271），apd 选路/写入均以阻水门过滤（apd.java:161-179,223-265,285-288）。
 * 宿主 washed_away_by_fluids 含 lever → 在 canHoldAnyFluid 把拉杆排除。
 */
@Mixin(FlowingFluid.class)
public abstract class R196LeverBlocksFluidMixin {
	@Inject(method = "canHoldAnyFluid", at = @At("HEAD"), cancellable = true)
	private static void mite$r196LeverBlocksFluid(BlockState state, CallbackInfoReturnable<Boolean> cir) {
		if (state.is(Blocks.LEVER)) {
			cir.setReturnValue(false);
		}
	}
}
