package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** R196 aqe.isLegalAt/isLegalOn:59–85, shared by generation, survival and growth. */
public final class MiteSugarCanePlacement {
	private MiteSugarCanePlacement() { }

	public static boolean isLegalAt(LevelReader level, BlockPos pos) {
		BlockPos below = pos.below();
		BlockState soil = level.getBlockState(below);
		if (soil.is(Blocks.SUGAR_CANE)) {
			int height = 1;
			while (level.getBlockState(below.below(height)).is(Blocks.SUGAR_CANE)) height++;
			return height < 3;
		}
		return (soil.is(Blocks.GRASS_BLOCK) || soil.is(Blocks.DIRT) || soil.is(Blocks.SAND))
				&& hasAdjacentWater(level, below);
	}

	/** R196 water material: a water block (still or flowing), not a waterlogged block. */
	static boolean hasAdjacentWater(LevelReader level, BlockPos pos) {
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			if (level.getBlockState(pos.relative(direction)).is(Blocks.WATER)) return true;
		}
		return false;
	}
}
