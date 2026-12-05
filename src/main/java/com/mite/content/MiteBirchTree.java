package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** R196 aex.a; afe(true) writes with flag 3. Coordinates retain the original 0..255 domain. */
public final class MiteBirchTree {
	private MiteBirchTree() {}
	static boolean replaceable(BlockState state) {
		// aqz.P contains exactly the four R196 leaf subtypes.
		return state.isAir() || state.is(Blocks.OAK_LEAVES) || state.is(Blocks.SPRUCE_LEAVES)
				|| state.is(Blocks.BIRCH_LEAVES) || state.is(Blocks.JUNGLE_LEAVES);
	}
	public static boolean generate(ServerLevel level, BlockPos origin, RandomSource random) {
		return generate(level, origin, random::nextInt, 3);
	}
	/** acz.Q = aex(false); unlike afr/afx/aga, aex has no post-tree snow pass. */
	public static boolean generateNatural(WorldGenLevel level, BlockPos origin, java.util.Random random) {
		return generate(level, origin, random::nextInt, 2);
	}
	private static boolean generate(WorldGenLevel level, BlockPos origin,
			java.util.function.IntUnaryOperator random, int flags) {
		int x = origin.getX(), y = origin.getY(), z = origin.getZ();
		int height = random.applyAsInt(3) + 5;
		boolean clear = true;
		if (y < 1 || y + height + 1 > 256) return false;
		for (int yy = y; yy <= y + 1 + height; yy++) {
			int radius = yy == y ? 0 : 1;
			if (yy >= y + 1 + height - 2) radius = 2;
			for (int xx = x - radius; xx <= x + radius && clear; xx++) {
				for (int zz = z - radius; zz <= z + radius && clear; zz++) {
					if (yy < 0 || yy >= 256 || !replaceable(level.getBlockState(new BlockPos(xx, yy, zz)))) clear = false;
				}
			}
		}
		if (!clear) return false;
		BlockState soil = level.getBlockState(origin.below());
		if (!(soil.is(Blocks.GRASS_BLOCK) || soil.is(Blocks.DIRT)) || y >= 256 - height - 1) return false;
		level.setBlock(origin.below(), Blocks.DIRT.defaultBlockState(), flags);
		for (int yy = y - 3 + height; yy <= y + height; yy++) {
			int delta = yy - (y + height);
			int radius = 1 - delta / 2;
			for (int xx = x - radius; xx <= x + radius; xx++) {
				int dx = xx - x;
				for (int zz = z - radius; zz <= z + radius; zz++) {
					int dz = zz - z;
					if (Math.abs(dx) != radius || Math.abs(dz) != radius || random.applyAsInt(2) != 0 && delta != 0) {
						BlockPos leaf = new BlockPos(xx, yy, zz);
						if (replaceable(level.getBlockState(leaf))) level.setBlock(leaf, Blocks.BIRCH_LEAVES.defaultBlockState(), flags);
					}
				}
			}
		}
		for (int dy = 0; dy < height; dy++) {
			BlockPos trunk = origin.above(dy);
			if (replaceable(level.getBlockState(trunk))) level.setBlock(trunk, Blocks.BIRCH_LOG.defaultBlockState(), flags);
		}
		return true;
	}
}
