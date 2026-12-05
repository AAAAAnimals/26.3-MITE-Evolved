package com.mite.content;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;

/** Natural conifers: afr (tall) and afx(false), including post-tree snow. */
public final class MiteNaturalSpruce {
	private MiteNaturalSpruce() { }

	public static boolean generate(WorldGenLevel level, Random random, int x, int y, int z, boolean tall) {
		int height, bare, crown, maxRadius;
		if (tall) {
			height = random.nextInt(5) + 7;
			bare = height - random.nextInt(2) - 3;
			crown = height - bare;
			maxRadius = 1 + random.nextInt(crown + 1);
		} else {
			height = random.nextInt(4) + 6;
			bare = 1 + random.nextInt(2);
			crown = height - bare;
			maxRadius = 2 + random.nextInt(2);
		}
		int limit = tall ? 128 : 256; // afr:11 versus afx:15
		if (y < 1 || y + height + 1 > limit) return false;
		for (int yy = y; yy <= y + 1 + height; yy++) {
			int radius = yy - y < bare ? 0 : maxRadius;
			for (int xx = x - radius; xx <= x + radius; xx++) {
				for (int zz = z - radius; zz <= z + radius; zz++) {
					if (yy < 0 || yy >= limit || !MiteBirchTree.replaceable(level.getBlockState(new BlockPos(xx, yy, zz))))
						return false;
				}
			}
		}
		var soil = level.getBlockState(new BlockPos(x, y - 1, z));
		if (!(soil.is(Blocks.GRASS_BLOCK) || soil.is(Blocks.DIRT)) || y >= limit - height - 1) return false;
		level.setBlock(new BlockPos(x, y - 1, z), Blocks.DIRT.defaultBlockState(), 2);
		int snowRadius;
		int trunkLength;
		if (tall) {
			int radius = 0;
			for (int yy = y + height; yy >= y + bare; yy--) {
				leaves(level, x, yy, z, radius);
				if (radius >= 1 && yy == y + bare + 1) radius--;
				else if (radius < maxRadius) radius++;
			}
			snowRadius = radius; // afr:70-71 uses the final radius, not its maximum.
			trunkLength = height - 1;
		} else {
			int radius = random.nextInt(2), threshold = 1, reset = 0;
			snowRadius = 0;
			for (int layer = 0; layer <= crown; layer++) {
				if (leaves(level, x, y + height - layer, z, radius)) snowRadius = Math.max(snowRadius, radius);
				if (radius >= threshold) {
					radius = reset;
					reset = 1;
					if (++threshold > maxRadius) threshold = maxRadius;
				} else radius++;
			}
			trunkLength = height - random.nextInt(3);
		}
		for (int dy = 0; dy < trunkLength; dy++) {
			BlockPos pos = new BlockPos(x, y + dy, z);
			if (MiteBirchTree.replaceable(level.getBlockState(pos)))
				level.setBlock(pos, Blocks.SPRUCE_LOG.defaultBlockState(), 2);
		}
		MiteSurfaceSnow.coverTree(level, x - snowRadius, z - snowRadius, x + snowRadius, z + snowRadius);
		return true;
	}

	private static boolean leaves(WorldGenLevel level, int x, int y, int z, int radius) {
		boolean placed = false;
		for (int xx = x - radius; xx <= x + radius; xx++) {
			for (int zz = z - radius; zz <= z + radius; zz++) {
				BlockPos pos = new BlockPos(xx, y, zz);
				// Validated volume contains air or the four canonical leaves.
				if ((Math.abs(xx - x) != radius || Math.abs(zz - z) != radius || radius <= 0)
						&& !level.getBlockState(pos).isSolidRender()) {
					level.setBlock(pos, Blocks.SPRUCE_LEAVES.defaultBlockState(), 2);
					placed = true;
				}
			}
		}
		return placed;
	}
}
