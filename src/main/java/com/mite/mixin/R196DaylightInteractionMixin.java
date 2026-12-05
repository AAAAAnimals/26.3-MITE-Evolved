package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A484: ans extends amw, and neither overrides aqz.onBlockActivated (aqz:1554-1555).
 * Its inherited false maps to the modern default useWithoutItem PASS
 * (BlockBehaviour:192-195). Cancel before the modern INVERTED cycle, state write,
 * BLOCK_CHANGE event and immediate signal recalculation (DaylightDetectorBlock:66-80).
 * Normal light calculation/ticking and pre-existing inverted states are outside this fix.
 */
@Mixin(DaylightDetectorBlock.class)
public abstract class R196DaylightInteractionMixin {
    @Inject(
        method = "useWithoutItem(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
        at = @At("HEAD"), cancellable = true, require = 1, allow = 1
    )
    private void mite$r196DaylightInteraction(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
        cir.setReturnValue(InteractionResult.PASS);
    }
}
