package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteOozeMining;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Invoke the R196 rare-Ooze check once after a successful server-authoritative removal. */
@Mixin(ServerPlayerGameMode.class)
public abstract class R196OozeMiningMixin {
	@WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
	private boolean mite$afterRemoval(ServerLevel level, BlockPos pos, boolean move,
			Operation<Boolean> original) {
		BlockState minedState = level.getBlockState(pos);
		boolean removed = original.call(level, pos, move);
		if (removed) MiteOozeMining.afterSuccessfulRemoval(level, pos, minedState);
		return removed;
	}
}
