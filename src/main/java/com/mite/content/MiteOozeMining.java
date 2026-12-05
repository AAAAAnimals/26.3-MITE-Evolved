package com.mite.content;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.state.BlockState;

/** R196 jw.d(x,y,z): rare Ooze emergence from a stone block beside a successfully mined block. */
public final class MiteOozeMining {
	private MiteOozeMining() {}

	public static boolean qualifies(BlockState minedState) {
		return qualifies(minedState, MiteToolStats::requiresTool);
	}

	static boolean qualifies(BlockState minedState, java.util.function.Predicate<BlockState> requiresTool) {
		return MiteOpaqueStandardForm.isOpaqueStandardFormCube(minedState) && requiresTool.test(minedState);
	}

	/** R196 jw.java:75-81: random 0..5 selects -X,+X,-Y,+Y,-Z,+Z in that order. */
	public static BlockPos selectedCandidate(BlockPos minedPos, int directionRoll) {
		return switch (directionRoll) {
			case 0 -> minedPos.west();
			case 1 -> minedPos.east();
			case 2 -> minedPos.below();
			case 3 -> minedPos.above();
			case 4 -> minedPos.north();
			case 5 -> minedPos.south();
			default -> throw new IllegalArgumentException("directionRoll must be in [0,5]");
		};
	}

	/** Pure geometry predicate kept separate so the exact one-open-face test can be regression tested. */
	public static boolean hasExactlyOneNonStoneNeighbor(BlockPos candidate, Function<BlockPos, BlockState> stateAt) {
		int nonStone = 0;
		for (Direction direction : Direction.values()) {
			if (!stateAt.apply(candidate.relative(direction)).is(Blocks.STONE) && ++nonStone > 1) return false;
		}
		return nonStone == 1;
	}

	/** Call once, server-side, only after the player actually removed the mined block. */
	public static void afterSuccessfulRemoval(ServerLevel level, BlockPos minedPos, BlockState minedState) {
		if (!qualifies(minedState)) return;
		RandomSource random = level.getRandom();
		if (random.nextInt(100) != 0) return;

		int directionRoll = random.nextInt(6);
		BlockPos candidate = selectedCandidate(minedPos, directionRoll);
		if (!level.getBlockState(candidate).is(Blocks.STONE)
				|| !hasExactlyOneNonStoneNeighbor(candidate, level::getBlockState)) return;

		if (!level.removeBlock(candidate, false)) return;
		MiteOoze ooze = MiteEntities.OOZE.create(level, EntitySpawnReason.TRIGGERED);
		if (ooze == null) return;
		ooze.setSize(1, true);
		ooze.setPos(candidate.getX() + 0.5, candidate.getY() + 0.25, candidate.getZ() + 0.5);
		ooze.setYRot(random.nextFloat() * 360.0F);
		ooze.setXRot(0.0F);
		if (level.addFreshEntity(ooze)) ooze.playEmergenceSound();
	}
}
