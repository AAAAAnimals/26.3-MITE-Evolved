package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 降水随机刻特例 {@code aqz.g(World,x,y,z)}（canonical 默认空实现；全库唯一覆写 = 炼药锅
 * {@code anj.java:169-176}）：降雨时 {@code world.s.nextInt(20)==1} 且水位 &lt; 3 → 水位 +1
 * （{@code world.b(x,y,z, level+1, 2)}）。
 *
 * <p>消费点：回补本体顶层列的 {@code aqz.s[id].g(...)}（{@code js:851} / 常规 {@code js:994}）。
 * 只有炼药锅消费 {@code nextInt(20)}，其余方块不消费随机（忠实保留）。
 */
public final class MiteRainCauldron {
	private MiteRainCauldron() {
	}

	public static void randomTickForPrecipitation(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(Blocks.CAULDRON) && !state.is(Blocks.WATER_CAULDRON)) {
			return;
		}

		// anj.java:169-175: draw before reading the fill, even for a full cauldron.
		if (level.getRandom().nextInt(20) == 1) {
			int water = state.is(Blocks.CAULDRON) ? 0 : state.getValue(LayeredCauldronBlock.LEVEL);
			if (water < 3) {
				level.setBlock(pos, Blocks.WATER_CAULDRON.defaultBlockState()
						.setValue(LayeredCauldronBlock.LEVEL, water + 1), 2);
			}
		}
	}
}
