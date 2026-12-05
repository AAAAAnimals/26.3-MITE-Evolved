package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/** agb: adc:35-40 jungle vine feature (50 attempts per chunk, starting at y=64). */
public final class MiteJungleVines {
	/** face order 2..5 of {@code s.a}/{@code r.e} maps to these outward directions and metadata bits. */
	private static final Direction[] FACES = { null, null, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST };

	private MiteJungleVines() { }

	public static void generate(WorldGenLevel level, java.util.Random random, int x, int startY, int z) {
		int baseX = x, baseZ = z;
		for (int y = startY; y < 128; y++) {
			BlockPos pos = new BlockPos(x, y, z);
			if (level.isEmptyBlock(pos)) {
				for (int face = 2; face <= 5; face++) {
					Direction outward = FACES[face];
					BlockPos support = pos.relative(outward.getOpposite());
					if (supportable(level.getBlockState(support))) {
						level.setBlock(pos, Blocks.VINE.defaultBlockState()
								.setValue(VineBlock.getPropertyForFace(outward.getOpposite()), true), 2);
						break;
					}
				}
			} else {
				x = baseX + random.nextInt(4) - random.nextInt(4);
				z = baseZ + random.nextInt(4) - random.nextInt(4);
			}
		}
	}

	/** arm.d:156-163: an opaque standard-form cube or leaves. */
	private static boolean supportable(BlockState state) {
		if (state.is(Blocks.OAK_LEAVES) || state.is(Blocks.SPRUCE_LEAVES)
				|| state.is(Blocks.BIRCH_LEAVES) || state.is(Blocks.JUNGLE_LEAVES)) return true;
		return !state.isAir() && state.canOcclude();
	}
}
