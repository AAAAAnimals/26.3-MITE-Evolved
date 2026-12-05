package com.mite.mixin;

import com.mite.content.MiteBlocks;
import com.mite.content.MiteNetherWorldAdapter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom lava uses block ticks; detached vanilla lava is handed off before native retraction. */
@Mixin(FlowingFluid.class)
public abstract class R196MiteLavaFlowTickMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 1)
    private void mite$useR196Flow(ServerLevel level, BlockPos pos, BlockState blockState, FluidState fluidState,
                                  CallbackInfo ci) {
        if (blockState.is(MiteBlocks.NETHER_LAVA_FLOW) || blockState.is(MiteBlocks.NETHER_LAVA_STILL)
                || (blockState.is(Blocks.LAVA) && blockState.getValue(LiquidBlock.LEVEL) >= 8
                        && MiteNetherWorldAdapter.tryNativeLavaFreefall(level, pos))) {
            ci.cancel();
        }
    }
}
