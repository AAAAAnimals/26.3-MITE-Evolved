package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 aow/amw inherit aqz's ordinary redstone defaults; analog output is separate. */
@Mixin(JukeboxBlock.class)
public abstract class R196JukeboxPowerMixin {
    @Inject(method = "isSignalSource(Lnet/minecraft/world/level/block/state/BlockState;)Z",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void mite$jukeboxNotSignalSource(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

    @Inject(method = "ownSignal(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)I",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void mite$jukeboxNoOwnSignal(BlockState state, BlockGetter level, BlockPos pos,
                                        CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(0);
    }
}
