package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** afg(3, 0): the short jungle shrub (jungle log trunk, oak leaves), natural flag 2. */
public final class MiteJungleShrub {
	private MiteJungleShrub() { }

	public static boolean generate(WorldGenLevel level, java.util.Random random, int x, int y, int z) {
		while (y > 0) {
			BlockState state = level.getBlockState(new BlockPos(x, y, z));
			if (!(state.isAir() || state.is(Blocks.OAK_LEAVES) || state.is(Blocks.SPRUCE_LEAVES)
					|| state.is(Blocks.BIRCH_LEAVES) || state.is(Blocks.JUNGLE_LEAVES))) break;
			y--;
		}
		BlockState soil = level.getBlockState(new BlockPos(x, y, z));
		if (soil.is(Blocks.DIRT) || soil.is(Blocks.GRASS_BLOCK)) {
			y++;
			level.setBlock(new BlockPos(x, y, z), Blocks.JUNGLE_LOG.defaultBlockState(), 2);
			for (int yy = y; yy <= y + 2; yy++) {
				int radius = 2 - (yy - y);
				for (int xx = x - radius; xx <= x + radius; xx++) for (int zz = z - radius; zz <= z + radius; zz++) {
					int dx = xx - x, dz = zz - z;
					if ((Math.abs(dx) != radius || Math.abs(dz) != radius || random.nextInt(2) != 0)
							&& !level.getBlockState(new BlockPos(xx, yy, zz)).canOcclude()) {
						level.setBlock(new BlockPos(xx, yy, zz), Blocks.OAK_LEAVES.defaultBlockState(), 2);
					}
				}
			}
		}
		return true;
	}
}
