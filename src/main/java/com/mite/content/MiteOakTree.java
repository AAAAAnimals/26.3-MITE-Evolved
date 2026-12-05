package com.mite.content;

import java.util.function.IntUnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/** aga: R196 ordinary oak/jungle generator, including the jungle vine and cocoa branches. */
public final class MiteOakTree {
	private MiteOakTree() {}

	public static boolean generate(WorldGenLevel level, BlockPos origin, RandomSource random) {
		return generate(level, origin, random::nextInt, 4, 0, 0, false, false);
	}

	/** aqi uses aga with vines=false for both ordinary oak and single jungle saplings. */
	public static boolean generate(WorldGenLevel level, BlockPos origin, RandomSource random, int minimumHeight, boolean jungle) {
		int type = jungle ? 3 : 0;
		return generate(level, origin, random::nextInt, minimumHeight, type, type, false, false);
	}

	/** aga(false): ordinary natural oak. */
	public static boolean generateNatural(WorldGenLevel level, BlockPos origin, java.util.Random random) {
		return generate(level, origin, random::nextInt, 4, 0, 0, false, true);
	}

	/** adc:21 aga(false, 4+nextInt(7), 3, 3, true): natural jungle tree with vines and cocoa. */
	public static boolean generateNaturalJungle(WorldGenLevel level, BlockPos origin, java.util.Random random, int minimumHeight) {
		return generate(level, origin, random::nextInt, minimumHeight, 3, 3, true, true);
	}

	private static boolean generate(WorldGenLevel level, BlockPos origin, IntUnaryOperator random,
			int minimumHeight, int logType, int leafType, boolean vines, boolean natural) {
		int flags = natural ? 2 : 3;
		int x = origin.getX(), y = origin.getY(), z = origin.getZ();
		int height = random.applyAsInt(3) + minimumHeight;
		if (y < 1 || y + height + 1 > 256) return false;
		for (int yy = y; yy <= y + 1 + height; yy++) {
			int radius = yy == y ? 0 : (yy >= y + 1 + height - 2 ? 2 : 1);
			for (int xx = x - radius; xx <= x + radius; xx++) for (int zz = z - radius; zz <= z + radius; zz++) {
				if (yy < 0 || yy >= 256 || !clearance(level.getBlockState(new BlockPos(xx, yy, zz)))) return false;
			}
		}
		BlockState soil = level.getBlockState(origin.below());
		if (!(soil.is(Blocks.GRASS_BLOCK) || soil.is(Blocks.DIRT)) || y >= 256 - height - 1) return false;
		level.setBlock(origin.below(), Blocks.DIRT.defaultBlockState(), flags);
		BlockState log = logState(logType), leaves = leafState(leafType);
		for (int yy = y - 3 + height; yy <= y + height; yy++) {
			int delta = yy - (y + height);
			int radius = 1 - delta / 2;
			for (int xx = x - radius; xx <= x + radius; xx++) for (int zz = z - radius; zz <= z + radius; zz++) {
				int dx = xx - x, dz = zz - z;
				// aga:73 deliberately differs from aex:54. Preserve its signed comparisons.
				if (dx != radius || -dx != radius || dz != radius || -dz != radius || random.applyAsInt(2) != 0 && delta != 0) {
					BlockPos leaf = new BlockPos(xx, yy, zz);
					if (MiteBirchTree.replaceable(level.getBlockState(leaf))) level.setBlock(leaf, leaves, flags);
				}
			}
		}
		for (int dy = 0; dy < height; dy++) {
			BlockPos trunk = origin.above(dy);
			if (MiteBirchTree.replaceable(level.getBlockState(trunk))) {
				level.setBlock(trunk, log, flags);
				if (vines && dy > 0) {
					if (random.applyAsInt(3) > 0 && level.isEmptyBlock(trunk.west())) vine(level, trunk.west(), Direction.WEST, flags);
					if (random.applyAsInt(3) > 0 && level.isEmptyBlock(trunk.east())) vine(level, trunk.east(), Direction.EAST, flags);
					if (random.applyAsInt(3) > 0 && level.isEmptyBlock(trunk.north())) vine(level, trunk.north(), Direction.NORTH, flags);
					if (random.applyAsInt(3) > 0 && level.isEmptyBlock(trunk.south())) vine(level, trunk.south(), Direction.SOUTH, flags);
				}
			}
		}
		if (vines) {
			// aga:107-133: hanging vines under the leaf layer.
			for (int yy = y - 3 + height; yy <= y + height; yy++) {
				int delta = yy - (y + height);
				int radius = 2 - delta / 2;
				for (int xx = x - radius; xx <= x + radius; xx++) for (int zz = z - radius; zz <= z + radius; zz++) {
					if (!level.getBlockState(new BlockPos(xx, yy, zz)).is(net.minecraft.tags.BlockTags.LEAVES)) continue;
					if (random.applyAsInt(4) == 0 && level.isEmptyBlock(new BlockPos(xx - 1, yy, zz))) vineDown(level, new BlockPos(xx - 1, yy, zz), Direction.WEST, flags);
					if (random.applyAsInt(4) == 0 && level.isEmptyBlock(new BlockPos(xx + 1, yy, zz))) vineDown(level, new BlockPos(xx + 1, yy, zz), Direction.EAST, flags);
					if (random.applyAsInt(4) == 0 && level.isEmptyBlock(new BlockPos(xx, yy, zz - 1))) vineDown(level, new BlockPos(xx, yy, zz - 1), Direction.NORTH, flags);
					if (random.applyAsInt(4) == 0 && level.isEmptyBlock(new BlockPos(xx, yy, zz + 1))) vineDown(level, new BlockPos(xx, yy, zz + 1), Direction.SOUTH, flags);
				}
			}
			// aga:135-144: jungle cocoa pods.
			if (random.applyAsInt(5) == 0 && height > 5) {
				for (int row = 0; row < 2; row++) {
					for (int side = 0; side < 4; side++) {
						if (random.applyAsInt(4 - row) != 0) continue;
						int age = random.applyAsInt(3);
						Direction facing = switch (side) {
							case 0 -> Direction.NORTH;
							case 1 -> Direction.EAST;
							case 2 -> Direction.SOUTH;
							default -> Direction.WEST;
						};
						BlockPos pod = new BlockPos(x + facing.getStepX(), y + height - 5 + row, z + facing.getStepZ());
						// A01-005: canonical aga.java:135-140（aga.java:140 metadata = age<<2 | var12）+
						// r.java:2-7（r.f={2,3,0,1} 把 side 序号映到 r.a/r.b 偏移 ⇒ side0=北/1=东/2=南/3=西）+
						// anm.java:80-89（getFaceMountedTo: metadata&3 0=北/1=东/2=南/3=西）+
						// BlockMounted.java:15-17,54-56（getDirectionOfSupportBlock = face.getAntiNormal()
						// ⇒ EnumFace.java:97-109 反法线 = 指向树干的支撑方向）。
						// 现代 CocoaBlock.canSurvive（CocoaBlock.java:54-57）沿 FACING 找支撑 ⇒ 天然生成的
						// FACING 必须取反为指向树干（与旧 metadata 语义一致），否则支撑判定永远失败。
						level.setBlock(pod, Blocks.COCOA.defaultBlockState()
								.setValue(CocoaBlock.FACING, facing.getOpposite()).setValue(CocoaBlock.AGE, age), flags);
					}
				}
			}
		}
		if (natural) MiteSurfaceSnow.coverTree(level, x - 2, z - 2, x + 2, z + 2);
		return true;
	}

	static BlockState logState(int type) {
		return switch (type) {
			case 3 -> Blocks.JUNGLE_LOG.defaultBlockState();
			case 2 -> Blocks.BIRCH_LOG.defaultBlockState();
			case 1 -> Blocks.SPRUCE_LOG.defaultBlockState();
			default -> Blocks.OAK_LOG.defaultBlockState();
		};
	}

	static BlockState leafState(int type) {
		return switch (type) {
			case 3 -> Blocks.JUNGLE_LEAVES.defaultBlockState();
			case 2 -> Blocks.BIRCH_LEAVES.defaultBlockState();
			case 1 -> Blocks.SPRUCE_LEAVES.defaultBlockState();
			default -> Blocks.OAK_LEAVES.defaultBlockState();
		};
	}

	/** aga:87-102 trunk vine; outward is the direction from the support block to the vine. */
	static void vine(WorldGenLevel level, BlockPos pos, Direction outward, int flags) {
		if (level.isEmptyBlock(pos)) {
			level.setBlock(pos, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(outward.getOpposite()), true), flags);
		}
	}

	/** aga.b:160-166: place a vine and grow it down while the block below is air. */
	private static void vineDown(WorldGenLevel level, BlockPos pos, Direction outward, int flags) {
		level.setBlock(pos, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(outward.getOpposite()), true), flags);
		BlockPos below = pos.below();
		for (int remaining = 4; level.isEmptyBlock(below) && remaining > 0; remaining--) {
			level.setBlock(below, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(outward.getOpposite()), true), flags);
			below = below.below();
		}
	}

	static boolean clearance(BlockState state) {
		return MiteBirchTree.replaceable(state) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
				|| state.is(Blocks.OAK_LOG) || state.is(Blocks.SPRUCE_LOG) || state.is(Blocks.BIRCH_LOG) || state.is(Blocks.JUNGLE_LOG);
	}
}
