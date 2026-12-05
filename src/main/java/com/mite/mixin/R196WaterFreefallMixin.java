package com.mite.mixin;

import com.mite.content.MiteScheduledBlockChange;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-388：R196 apd.updateTick 先 handleFreefall（apd.java:29-49）：最近玩家水平距平方&lt;256、下方 AIR、上方非水、
 * 四邻无静水 → 原格写 AIR，下格写同流动水 meta0，并登记 8 tick 后转流动 meta1；返回不再原位扩散。
 * 端口中 R196「流动水 meta0」= 桶放置后仍带 16tick→LEVEL1 计划的 WATER 源（wr.java:217-233），以此限定入口。
 */
@Mixin(FlowingFluid.class)
public abstract class R196WaterFreefallMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void mite$r196WaterFreefall(ServerLevel level, BlockPos pos, BlockState blockState, FluidState fluidState,
			CallbackInfo ci) {
		if (!blockState.is(Blocks.WATER) || blockState.getValue(LiquidBlock.LEVEL) != 0) return;
		if (!MiteScheduledBlockChange.isScheduledToBecome(level, pos, Blocks.WATER, 1)) return;
		double best = Double.MAX_VALUE;
		for (Player p : level.players()) {
			double dx = p.getX() - pos.getX(), dz = p.getZ() - pos.getZ();
			best = Math.min(best, dx * dx + dz * dz);
		}
		if (best >= 256.0) return;
		BlockPos below = pos.below();
		if (!level.getBlockState(below).isAir()) return;
		if (level.getFluidState(pos.above()).is(Fluids.WATER) || level.getFluidState(pos.above()).is(Fluids.FLOWING_WATER)) return;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockState n = level.getBlockState(pos.relative(d));
			if (n.is(Blocks.WATER) && n.getValue(LiquidBlock.LEVEL) == 0) return;
		}
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(below, Blocks.WATER.defaultBlockState(), 3);
		MiteScheduledBlockChange.schedule(level, below, Blocks.WATER,
				Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1), 8);
		ci.cancel();
	}
}
