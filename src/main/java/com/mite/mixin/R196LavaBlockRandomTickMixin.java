package com.mite.mixin;

import com.mite.content.MiteBlockFX;
import com.mite.content.MiteScheduledBlockChange;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** LiquidBlock:91-92 delegates to fluid, which ServerLevel:533-535 already ticks independently. */
@Mixin(LiquidBlock.class)
public abstract class R196LavaBlockRandomTickMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void mite$oneLavaTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!state.getFluidState().is(FluidTags.LAVA)) return;
        ci.cancel();
        // A-392: overworld native fluid random tick is cancelled (A-391); canonical js.java:1000-1019 block chain
        // is the only entry there, so forward once to the fluid (ape.java:31-99 via R196LavaRandomTickMixin).
        if (level.dimension() == Level.OVERWORLD) state.getFluidState().randomTick(level, pos, random);
    }

    /** R196 apc.checkForHarden -> abw:5966-5979; only the admitted ordinary server lava leaf. */
    @Inject(
            method = "shouldSpreadLiquid(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;",
                    ordinal = 1),
            cancellable = true,
            require = 1)
    private void mite$r196LavaSideWater(Level level, BlockPos pos, BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (!(level instanceof ServerLevel serverLevel) || !state.is(Blocks.LAVA)) return;
        if (!serverLevel.getBlockState(pos).is(Blocks.LAVA)) {
            cir.setReturnValue(true);
            return;
        }
        MiteBlockFX.lavaMixingWithWater(serverLevel, pos);
        FluidState source = serverLevel.getFluidState(pos);
        boolean fullSource = source.isSource() && source.isFull();
        BlockState hardened = (fullSource && !MiteScheduledBlockChange.isScheduledToBecome(serverLevel, pos, Blocks.LAVA, -1)
                ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState();
        serverLevel.setBlock(pos, hardened, 3);
        cir.setReturnValue(false);
    }
}
