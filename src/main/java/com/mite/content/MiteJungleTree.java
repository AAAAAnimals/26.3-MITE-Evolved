package com.mite.content;

import java.util.function.IntUnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/** afo.a and its crown helper; sapling generation writes flag 3, natural generation flag 2. */
public final class MiteJungleTree {
	@FunctionalInterface interface NextFloat { float next(); }
	private static final float[] SIN = new float[65536];
	static { for (int i = 0; i < SIN.length; i++) SIN[i] = (float)Math.sin(i * Math.PI * 2.0 / 65536.0); }
	private MiteJungleTree() {}
	private static float sin(float angle) { return SIN[(int)(angle * 10430.378F) & 65535]; }
	private static float cos(float angle) { return SIN[(int)(angle * 10430.378F + 16384.0F) & 65535]; }

	/** Sapling growth (afe writes flag 3). */
	public static boolean generate(WorldGenLevel level, BlockPos origin, RandomSource random, int minimumHeight) {
		return generate(level, origin, random::nextInt, random::nextFloat, minimumHeight, 3);
	}

	/** adc:21 afo(false, 10+nextInt(20), 3, 3): natural jungle giant (flag 2). */
	public static boolean generateNatural(WorldGenLevel level, BlockPos origin, java.util.Random random, int minimumHeight) {
		return generate(level, origin, random::nextInt, random::nextFloat, minimumHeight, 2);
	}

	private static boolean generate(WorldGenLevel level, BlockPos origin, IntUnaryOperator nextInt, NextFloat nextFloat, int minimumHeight, int flags) {
		int x = origin.getX(), y = origin.getY(), z = origin.getZ();
		int height = nextInt.applyAsInt(3) + minimumHeight;
		if (y < 1 || y + height + 1 > 256) return false;
		for (int yy = y; yy <= y + height + 1; yy++) {
			int radius = yy == y ? 1 : 2;
			for (int xx = x - radius; xx <= x + radius; xx++) for (int zz = z - radius; zz <= z + radius; zz++) {
				BlockState state = level.getBlockState(new BlockPos(xx, yy, zz));
				if (yy < 0 || yy >= 256 || !(MiteOakTree.clearance(state) || sapling(state))) return false;
			}
		}
		BlockState soil = level.getBlockState(origin.below());
		if (!(soil.is(Blocks.GRASS_BLOCK) || soil.is(Blocks.DIRT)) || y >= 256 - height - 1) return false;
		level.setBlock(origin.below(), Blocks.DIRT.defaultBlockState(), 2);
		level.setBlock(origin.offset(1, -1, 0), Blocks.DIRT.defaultBlockState(), 2);
		level.setBlock(origin.offset(0, -1, 1), Blocks.DIRT.defaultBlockState(), 2);
		level.setBlock(origin.offset(1, -1, 1), Blocks.DIRT.defaultBlockState(), 2);
		crown(level, nextInt, x, z, y + height, 2, flags);
		for (int branchY = y + height - 2 - nextInt.applyAsInt(4); branchY > y + height / 2; branchY -= 2 + nextInt.applyAsInt(4)) {
			float angle = nextFloat.next() * (float)Math.PI * 2.0F;
			int xx = x + (int)(0.5F + cos(angle) * 4.0F);
			int zz = z + (int)(0.5F + sin(angle) * 4.0F);
			crown(level, nextInt, xx, zz, branchY, 0, flags);
			for (int step = 0; step < 5; step++) {
				xx = x + (int)(1.5F + cos(angle) * step);
				zz = z + (int)(1.5F + sin(angle) * step);
				level.setBlock(new BlockPos(xx, branchY - 3 + step / 2, zz), Blocks.JUNGLE_LOG.defaultBlockState(), flags);
			}
		}
		for (int dy = 0; dy < height; dy++) {
			trunk(level, nextInt, origin.above(dy), dy, Direction.WEST, Direction.NORTH, flags);
			if (dy < height - 1) {
				trunk(level, nextInt, origin.offset(1, dy, 0), dy, Direction.EAST, Direction.NORTH, flags);
				trunk(level, nextInt, origin.offset(1, dy, 1), dy, Direction.EAST, Direction.SOUTH, flags);
				trunk(level, nextInt, origin.offset(0, dy, 1), dy, Direction.WEST, Direction.SOUTH, flags);
			}
		}
		return true;
	}

	private static boolean sapling(BlockState state) {
		return state.is(Blocks.OAK_SAPLING) || state.is(Blocks.SPRUCE_SAPLING)
				|| state.is(Blocks.BIRCH_SAPLING) || state.is(Blocks.JUNGLE_SAPLING);
	}
	private static void trunk(WorldGenLevel level, IntUnaryOperator nextInt, BlockPos pos, int dy, Direction first, Direction second, int flags) {
		if (!MiteBirchTree.replaceable(level.getBlockState(pos))) return;
		level.setBlock(pos, Blocks.JUNGLE_LOG.defaultBlockState(), flags);
		if (dy > 0) {
			vine(level, nextInt, pos, first, flags);
			vine(level, nextInt, pos, second, flags);
		}
	}
	private static void vine(WorldGenLevel level, IntUnaryOperator nextInt, BlockPos trunk, Direction outward, int flags) {
		BlockPos pos = trunk.relative(outward);
		if (nextInt.applyAsInt(3) > 0 && level.isEmptyBlock(pos)) {
			level.setBlock(pos, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(outward.getOpposite()), true), flags);
		}
	}
	private static void crown(WorldGenLevel level, IntUnaryOperator nextInt, int x, int z, int top, int extra, int flags) {
		for (int y = top - 2; y <= top; y++) {
			int radius = extra + 1 - (y - top);
			for (int xx = x - radius; xx <= x + radius; xx++) {
				int dx = xx - x;
				for (int zz = z - radius; zz <= z + radius; zz++) {
					int dz = zz - z;
					if ((dx >= 0 || dz >= 0 || dx * dx + dz * dz <= radius * radius)
							&& (dx <= 0 && dz <= 0 || dx * dx + dz * dz <= (radius + 1) * (radius + 1))
							&& (nextInt.applyAsInt(4) != 0 || dx * dx + dz * dz <= (radius - 1) * (radius - 1))) {
						BlockPos leaf = new BlockPos(xx, y, zz);
						if (MiteBirchTree.replaceable(level.getBlockState(leaf))) level.setBlock(leaf, Blocks.JUNGLE_LEAVES.defaultBlockState(), flags);
					}
				}
			}
		}
	}
}
