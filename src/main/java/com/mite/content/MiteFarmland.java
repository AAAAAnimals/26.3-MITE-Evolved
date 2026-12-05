package com.mite.content;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * canonical {@code aof} 农田 metadata bit 8（{@code isFertilized:178-183}）→ 现代 farmland **方块状态属性**。
 *
 * <p>R196 把“已施肥”存于农田 metadata bit 8；现代 farmland 只有 {@code MOISTURE}，故以布尔属性
 * {@link #FERTILIZED} 表达（随方块状态持久化、随方块移动）。属性由 {@code com.mite.mixin.FarmlandBlockMixin}
 * 注入到 {@code FarmlandBlock.createBlockStateDefinition}。
 */
public final class MiteFarmland {
	private MiteFarmland() {
	}

	/** aof.m:104-126, in source iteration order. */
	public static boolean hasNearbyWater(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
		for (int x = -4; x <= 4; x++) for (int y = 0; y <= 1; y++) for (int z = -4; z <= 4; z++) {
			if (level.getBlockState(pos.offset(x, y, z)).is(net.minecraft.world.level.block.Blocks.WATER)) return true;
		}
		for (int x = -1; x <= 1; x++) for (int y = 0; y <= 1; y++) for (int z = -1; z <= 1; z++) {
			BlockState nearby = level.getBlockState(pos.offset(x, y, z));
			if (nearby.is(net.minecraft.world.level.block.Blocks.SNOW)
					|| nearby.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK)
					|| nearby.is(net.minecraft.world.level.block.Blocks.ICE)) return true;
		}
		return false;
	}

	/** canonical {@code aof.water:198-209}：农田含水量 &lt;7 → 置 7（flags 2）并返回 true；否则 false。 */
	public static boolean water(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
		BlockState state = level.getBlockState(pos);

		if (!state.is(net.minecraft.world.level.block.Blocks.FARMLAND)
				|| !state.hasProperty(net.minecraft.world.level.block.FarmlandBlock.MOISTURE)) {
			return false;
		}

		if (state.getValue(net.minecraft.world.level.block.FarmlandBlock.MOISTURE) >= 7) {
			return false;
		}

		level.setBlock(pos, state.setValue(net.minecraft.world.level.block.FarmlandBlock.MOISTURE, 7), 2);
		return true;
	}

	/** canonical {@code aof.getFertilizedBit():178}（bit 8）。 */
	public static final BooleanProperty FERTILIZED = BooleanProperty.create("mite_fertilized");

	public static boolean isFertilized(BlockState state) {
		return state.hasProperty(FERTILIZED) && state.getValue(FERTILIZED);
	}

	/** canonical {@code aof.setFertilized:187-192}（置位；不负责 blockFX）。 */
	public static BlockState setFertilized(BlockState state, boolean fertilized) {
		return state.hasProperty(FERTILIZED) ? state.setValue(FERTILIZED, fertilized) : state;
	}
}
