package com.mite.mixin;

import com.mite.content.MiteBlockFX;
import com.mite.content.MiteBlocks;
import com.mite.content.MiteNetherLavaBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.LavaFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ape:3-9,31-105: only stationary lava random-ticks; apd moving metadata zero is not stationary. */
@Mixin(LavaFluid.class)
public abstract class R196LavaRandomTickMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void mite$staticLava(ServerLevel level, BlockPos pos, FluidState fluid, RandomSource random, CallbackInfo ci) {
        ci.cancel();
        var block = level.getBlockState(pos);
        if (block.is(MiteBlocks.NETHER_LAVA_STILL)
                || block.is(Blocks.LAVA) && block.getValue(LiquidBlock.LEVEL) == 0) {
            // Vanilla lava follows the existing adapter's LEVEL0->11 projection. That projection's loss of
            // moving-ID10/metadata0 remains explicitly partial; custom FLOW metadata0 is excluded above.
            MiteNetherLavaBlock.randomTickStillLava(block, level, pos, random);
        }
    }

    // A385: apd:116-122 -> abw:5986-5997. Host has already checked DOWN, lava,
    // target WATER and LiquidBlock at this unique write site; do not repeat those reads.
    // Waterlogged non-LiquidBlock targets and upstream apd.o admission parity remain outside this leaf.
    @Inject(
            method = "spreadTo(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/material/FluidState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelAccessor;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"),
            cancellable = true,
            require = 1
    )
    private void mite$r196LavaDownWater(LevelAccessor level, BlockPos pos, BlockState state,
            Direction direction, FluidState target, CallbackInfo ci) {
        if (level instanceof ServerLevel serverLevel) {
            MiteBlockFX.lavaMixingWithWater(serverLevel, pos);
            serverLevel.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), 3);
            ci.cancel();
        }
    }
}
