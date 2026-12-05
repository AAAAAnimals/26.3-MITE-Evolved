package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** aqq.getGrowthRate:168-219; state bit8 is death, not crop blight. */
public final class MiteStemGrowth {
	public static final BooleanProperty DEAD = BooleanProperty.create("mite_dead");
	private MiteStemGrowth() {}
	public static float rate(ServerLevel level, BlockPos pos, BlockState state) {
		return rate(level, pos, state, false);
	}
	/** anr.k shares soil arithmetic with aqq but has its own climate and proximity factors. */
	public static float cropRate(ServerLevel level, BlockPos pos, BlockState state) {
		return rate(level, pos, state, true);
	}
	private static float rate(ServerLevel level, BlockPos pos, BlockState state, boolean crop) {
		BlockState below = level.getBlockState(pos.below());
		if (below.is(Blocks.FARMLAND) && below.getValue(FarmlandBlock.MOISTURE) == 0) return 0.0F;
		float rate = 1.0F;
		Block type = state.getBlock();
		boolean eastWest = sameType(level.getBlockState(pos.west()), type, crop) || sameType(level.getBlockState(pos.east()), type, crop);
		boolean northSouth = sameType(level.getBlockState(pos.north()), type, crop) || sameType(level.getBlockState(pos.south()), type, crop);
		boolean diagonal = sameType(level.getBlockState(pos.offset(-1, 0, -1)), type, crop)
				|| sameType(level.getBlockState(pos.offset(1, 0, -1)), type, crop)
				|| sameType(level.getBlockState(pos.offset(1, 0, 1)), type, crop)
				|| sameType(level.getBlockState(pos.offset(-1, 0, 1)), type, crop);
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			BlockState soil = level.getBlockState(pos.offset(x, -1, z));
			float contribution = 0.0F;
			if (soil.is(Blocks.FARMLAND)) {
				contribution = 1.0F;
				// aqq:194 compares the entire metadata, including fertilizer bit8.
				if (soil.getValue(FarmlandBlock.MOISTURE) > 0 || MiteFarmland.isFertilized(soil)) contribution = 3.0F;
			}
			if (x != 0 || z != 0) contribution /= 4.0F;
			rate += contribution;
		}
		if (diagonal || eastWest && northSouth) rate /= 2.0F;
		if (below.is(Blocks.FARMLAND) && MiteFarmland.isFertilized(below)) rate *= 1.5F;
		boolean melon = state.is(Blocks.MELON_STEM);
		float low = crop ? 0.8F : melon ? 1.0F : 0.6F, high = crop ? 1.2F : melon ? 1.4F : 1.0F;
		float temperature = com.mite.content.MiteAgricultureClimate.temperature(level, pos);
		float delta = temperature < low ? low - temperature : temperature > high ? temperature - high : 0.0F;
		rate *= Math.max(1.0F - delta / 1.0F, 0.0F);
		rate *= !crop && melon && MiteAgricultureClimate.isHumid(level, pos) ? 1.2F : 1.0F;
		return rate * 0.25F;
	}
	private static boolean sameType(BlockState neighbor, Block type, boolean crop) {
		// aqq dead stems share a block ID; anr dead crops use separate IDs.
		return neighbor.is(type) && (!crop || !MiteCropState.isDead(neighbor));
	}
}
