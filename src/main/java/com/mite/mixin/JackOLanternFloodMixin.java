package com.mite.mixin;

import com.mite.content.MiteJackOLantern;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE R120.3：南瓜灯被水淹没时熄灭（触发点：随机刻 / 邻居变化 / 调度 tick）。
 * 放置时触发见 {@link JackOLanternPlaceMixin}。逻辑见 {@link MiteJackOLantern}。
 */
@Mixin(BlockBehaviour.class)
public class JackOLanternFloodMixin {
	@Inject(method = "neighborChanged", at = @At("TAIL"))
	private void mite$checkFloodNeighbor(BlockState state, Level level, BlockPos pos, Block block,
			Orientation orientation, boolean movedByPiston, CallbackInfo ci) {
		MiteJackOLantern.scheduleIfFlooded(state, level, pos);
	}

	@Inject(method = "randomTick", at = @At("TAIL"))
	private void mite$checkFloodRandomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
			CallbackInfo ci) {
		MiteJackOLantern.scheduleIfFlooded(state, level, pos);
	}

	// Delayed conversion belongs to MiteBlockOperationQueue (BlockOperation:32-37).
}
