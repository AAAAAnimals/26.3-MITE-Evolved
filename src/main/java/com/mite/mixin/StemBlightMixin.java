package com.mite.mixin;

import com.mite.content.MiteCropBlight;
import com.mite.content.MiteFarmland;
import com.mite.content.MiteStemGrowth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** aqq.java:47-136: complete random-tick branch order; dead bit persists in block state. */
@Mixin(StemBlock.class)
public class StemBlightMixin {
	// aqq metadata 0 is a living, newly planted stem. Initialize at the stem's
	// own constructor registration; never clear persisted death during placement/ticks.
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target =
			"Lnet/minecraft/world/level/block/StemBlock;registerDefaultState(Lnet/minecraft/world/level/block/state/BlockState;)V"), index = 0)
	private BlockState mite$livingStemDefault(BlockState state) {
		return state.setValue(MiteStemGrowth.DEAD, false);
	}

	@Inject(method = "createBlockStateDefinition", at = @At("TAIL"))
	private void mite$deadState(StateDefinition.Builder<Block, BlockState> builder, CallbackInfo ci) {
		builder.add(MiteStemGrowth.DEAD);
	}
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$stemBlight(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		ci.cancel();
		MiteCropBlight legacy = level.getDataStorage().get(MiteCropBlight.TYPE);
		if (legacy != null && legacy.isBlighted(pos)) {
			state = state.setValue(MiteStemGrowth.DEAD, true);
			level.setBlock(pos, state, 2);
			legacy.setBlighted(pos, false);
		}
		if (state.getValue(MiteStemGrowth.DEAD)) return;
		float rate = MiteStemGrowth.rate(level, pos, state);
		// aqq:59 calls aof.m (nearby water/ice/snow), NOT aof.isFertilized.
		if (rate == 0.0F && !MiteFarmland.hasNearbyWater(level, pos.below())) {
			if (random.nextFloat() < 0.05F) level.setBlock(pos, state.setValue(MiteStemGrowth.DEAD, true), 2);
			return;
		}
		if (level.getRawBrightness(pos.above(), level.getSkyDarken()) < 15 || rate == 0.0F) return;
		if (random.nextInt((int)(25.0F / rate) + 1) != 0) return;
		int age = state.getValue(StemBlock.AGE);
		if (age < 7) {
			level.setBlock(pos, state.setValue(StemBlock.AGE, age + 1), 2);
		} else {
			if (random.nextInt(2) == 0) return;
			Block fruit = state.is(Blocks.PUMPKIN_STEM) ? Blocks.PUMPKIN : Blocks.MELON;
			if (level.getBlockState(pos.west()).is(fruit) || level.getBlockState(pos.east()).is(fruit)
					|| level.getBlockState(pos.north()).is(fruit) || level.getBlockState(pos.south()).is(fruit)) return;
			BlockPos target = switch (random.nextInt(4)) {
				case 0 -> pos.west(); case 1 -> pos.east(); case 2 -> pos.north(); default -> pos.south();
			};
			BlockState support = level.getBlockState(target.below());
			if (level.isEmptyBlock(target) && (support.is(Blocks.FARMLAND) || support.is(Blocks.DIRT) || support.is(Blocks.GRASS_BLOCK))) {
				level.setBlock(target, fruit.defaultBlockState(), 3);
				if (random.nextFloat() < 0.1F) level.setBlock(pos, state.setValue(MiteStemGrowth.DEAD, true), 2);
			}
		}
		if (random.nextInt(256) == 0) {
			BlockState below = level.getBlockState(pos.below());
			if (below.is(Blocks.FARMLAND) && MiteFarmland.isFertilized(below)) {
				level.setBlock(pos.below(), MiteFarmland.setFertilized(below, false), 2);
			}
		}
	}
}
