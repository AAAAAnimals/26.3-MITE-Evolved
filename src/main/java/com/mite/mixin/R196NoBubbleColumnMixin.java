package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Modern residue removal: R196 (1.6.4) has no bubble columns — soul sand / magma under water
 * never creates them (apd/BlockSoulSand have no column logic). Host BubbleColumnBlock.updateColumn:70
 * is the single creation entry (soul sand / magma block tick + fluid spread), so it is cancelled.
 */
@Mixin(BubbleColumnBlock.class)
public abstract class R196NoBubbleColumnMixin {
	@Inject(method = "updateColumn(Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
			at = @At("HEAD"), cancellable = true)
	private static void mite$noBubbleColumn(Block bubbleColumn, LevelAccessor level, BlockPos occupyAt, BlockState belowState, CallbackInfo ci) {
		ci.cancel();
	}
}