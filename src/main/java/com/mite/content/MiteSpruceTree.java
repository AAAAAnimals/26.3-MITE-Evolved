package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** afx.a, sapling path (world.decorating=false); no modern mega-spruce selection. */
public final class MiteSpruceTree {
	private MiteSpruceTree() {}
	public static boolean generate(ServerLevel level, BlockPos origin, RandomSource random) {
		int x = origin.getX(), y = origin.getY(), z = origin.getZ();
		int height = random.nextInt(4) + 6;
		int bare = 1 + random.nextInt(2);
		int crown = height - bare;
		int maxRadius = 2 + random.nextInt(2);
		boolean clear = true;
		if (y < 1 || y + height + 1 > 256) return false;
		for (int yy = y; yy <= y + 1 + height && clear; yy++) {
			int radius = yy - y < bare ? 0 : maxRadius;
			for (int xx = x - radius; xx <= x + radius && clear; xx++) {
				for (int zz = z - radius; zz <= z + radius && clear; zz++) {
					if (yy < 0 || yy >= 256 || !MiteBirchTree.replaceable(level.getBlockState(new BlockPos(xx, yy, zz)))) clear = false;
				}
			}
		}
		if (!clear) return false;
		BlockState soil = level.getBlockState(origin.below());
		if (!(soil.is(Blocks.GRASS_BLOCK) || soil.is(Blocks.DIRT)) || y >= 256 - height - 1) return false;
		level.setBlock(origin.below(), Blocks.DIRT.defaultBlockState(), 3);
		int radius = random.nextInt(2);
		int threshold = 1;
		int reset = 0;
		for (int layer = 0; layer <= crown; layer++) {
			int yy = y + height - layer;
			for (int xx = x - radius; xx <= x + radius; xx++) {
				int dx = xx - x;
				for (int zz = z - radius; zz <= z + radius; zz++) {
					int dz = zz - z;
					BlockPos leaf = new BlockPos(xx, yy, zz);
					// aqz.t is the opaque-cube table; validated volume contains only air/leaves.
					if ((Math.abs(dx) != radius || Math.abs(dz) != radius || radius <= 0)
							&& !level.getBlockState(leaf).isSolidRender()) {
						level.setBlock(leaf, Blocks.SPRUCE_LEAVES.defaultBlockState(), 3);
					}
				}
			}
			if (radius >= threshold) {
				radius = reset;
				reset = 1;
				if (++threshold > maxRadius) threshold = maxRadius;
			} else radius++;
		}
		int shortened = random.nextInt(3);
		for (int dy = 0; dy < height - shortened; dy++) {
			BlockPos trunk = origin.above(dy);
			if (MiteBirchTree.replaceable(level.getBlockState(trunk))) level.setBlock(trunk, Blocks.SPRUCE_LOG.defaultBlockState(), 3);
		}
		return true;
	}
}
