package com.mite.mixin;

import com.mite.content.MiteBlockFX;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** aon/apk.onNeighborBlockChange: super first, then lava above -> mixing FX -> dirt. */
@Mixin(BlockBehaviour.class)
public abstract class R196SoilLavaMixin {
    @Inject(method = "neighborChanged", at = @At("TAIL"))
    private void mite$lavaAboveSoil(BlockState state, Level level, BlockPos pos, Block neighbor,
            Orientation orientation, boolean moved, CallbackInfo ci) {
        if (level.isClientSide() || !(state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MYCELIUM))
                || !level.getBlockState(pos).is(state.getBlock())
                || !level.getBlockState(pos.above()).getFluidState().is(FluidTags.LAVA)) return;
        MiteBlockFX.lavaMixingWithWater(level, pos);
        level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 3);
    }
}
