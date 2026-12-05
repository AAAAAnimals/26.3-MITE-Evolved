package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/**
 * A-384：R196 amy.blocksFluids 恒 true（amy.java:144-147），apd 流动选路/写水均拒绝阻水方块（apd.java:161-179,223-266,285-288）。
 * 覆写 SimpleWaterloggedBlock 默认实现：铁轨不接受流体写入（WATERLOGGED 永不被普通水流置 true）。
 */
@Mixin(BaseRailBlock.class)
public abstract class R196RailBlocksFluidMixin implements SimpleWaterloggedBlock {
	@Override
	public boolean canPlaceLiquid(@Nullable LivingEntity user, BlockGetter level, BlockPos pos, BlockState state, Fluid type) {
		return false;
	}

	@Override
	public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
		return false;
	}
}
