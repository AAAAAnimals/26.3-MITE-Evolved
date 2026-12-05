package com.mite.content;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;

/** afy.a/b, selected unconditionally by adi.a. */
public final class MiteNaturalSwampTree {
	private MiteNaturalSwampTree() { }
	public static boolean generate(WorldGenLevel level, Random random, int x, int y, int z) {
		int height = random.nextInt(4) + 5;
		while (level.getBlockState(new BlockPos(x, y - 1, z)).is(Blocks.WATER)) y--;
		if (y < 1 || y + height + 1 > 128) return false;
		for (int yy = y; yy <= y + 1 + height; yy++) {
			int radius = yy == y ? 0 : 1;
			if (yy >= y + 1 + height - 2) radius = 3;
			for (int xx = x - radius; xx <= x + radius; xx++) for (int zz = z - radius; zz <= z + radius; zz++) {
				if (yy < 0 || yy >= 128) return false;
				var state = level.getBlockState(new BlockPos(xx, yy, zz));
				if (!MiteBirchTree.replaceable(state) && (!state.is(Blocks.WATER) || yy > y)) return false;
			}
		}
		var soil = level.getBlockState(new BlockPos(x, y - 1, z));
		if (!(soil.is(Blocks.GRASS_BLOCK) || soil.is(Blocks.DIRT)) || y >= 128 - height - 1) return false;
		level.setBlock(new BlockPos(x, y - 1, z), Blocks.DIRT.defaultBlockState(), 2);
		for (int yy = y - 3 + height; yy <= y + height; yy++) {
			int delta = yy - (y + height), radius = 2 - delta / 2;
			for (int xx = x - radius; xx <= x + radius; xx++) for (int zz = z - radius; zz <= z + radius; zz++) {
				if ((Math.abs(xx - x) != radius || Math.abs(zz - z) != radius || random.nextInt(2) != 0 && delta != 0)
						&& !level.getBlockState(new BlockPos(xx, yy, zz)).isSolidRender())
					level.setBlock(new BlockPos(xx, yy, zz), Blocks.OAK_LEAVES.defaultBlockState(), 2);
			}
		}
		for (int dy = 0; dy < height; dy++) {
			BlockPos pos = new BlockPos(x, y + dy, z);
			var state = level.getBlockState(pos);
			if (MiteBirchTree.replaceable(state) || state.is(Blocks.WATER))
				level.setBlock(pos, Blocks.OAK_LOG.defaultBlockState(), 2);
		}
		for (int yy = y - 3 + height; yy <= y + height; yy++) {
			int radius = 2 - (yy - (y + height)) / 2;
			for (int xx = x - radius; xx <= x + radius; xx++) for (int zz = z - radius; zz <= z + radius; zz++) {
				var state = level.getBlockState(new BlockPos(xx, yy, zz));
				if (!state.isAir() && MiteBirchTree.replaceable(state)) {
					if (random.nextInt(4) == 0 && level.getBlockState(new BlockPos(xx - 1, yy, zz)).isAir()) vine(level, xx - 1, yy, zz, 8);
					if (random.nextInt(4) == 0 && level.getBlockState(new BlockPos(xx + 1, yy, zz)).isAir()) vine(level, xx + 1, yy, zz, 2);
					if (random.nextInt(4) == 0 && level.getBlockState(new BlockPos(xx, yy, zz - 1)).isAir()) vine(level, xx, yy, zz - 1, 1);
					if (random.nextInt(4) == 0 && level.getBlockState(new BlockPos(xx, yy, zz + 1)).isAir()) vine(level, xx, yy, zz + 1, 4);
				}
			}
		}
		return true;
	}
	private static void vine(WorldGenLevel level, int x, int y, int z, int metadata) {
		var state = Blocks.VINE.defaultBlockState().setValue(switch (metadata) {
			case 8 -> VineBlock.EAST;
			case 2 -> VineBlock.WEST;
			case 1 -> VineBlock.SOUTH;
			case 4 -> VineBlock.NORTH;
			default -> throw new IllegalArgumentException("vine metadata " + metadata);
		}, true);
		level.setBlock(new BlockPos(x, y, z), state, 2);
		for (int remaining = 4; level.getBlockState(new BlockPos(x, --y, z)).isAir() && remaining > 0; remaining--)
			level.setBlock(new BlockPos(x, y, z), state, 2);
	}
}
