package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Scoped compatibility rule for the observed R196 raised-pour T-pit behavior. */
final class R196TWaterPit {
	private R196TWaterPit() { }

	static List<BlockPos> dryCenters(Level level, BlockPos pour) {
		List<BlockPos> centers = new ArrayList<>(4);
		for (Direction stem : Direction.Plane.HORIZONTAL) {
			if (matches(pour, stem, p -> level.hasChunkAt(p) && level.getBlockState(p).isAir(),
					p -> level.hasChunkAt(p) && isDrySolid(level.getBlockState(p)))) {
				centers.add(pour.below(2).relative(stem));
			}
		}
		return List.copyOf(centers);
	}

	static boolean canRetainWater(Level level, BlockPos pour, BlockPos center) {
		if (!level.hasChunkAt(center) || !level.getBlockState(center).is(Blocks.WATER)) return false;
		for (Direction stem : Direction.Plane.HORIZONTAL) {
			if (!center.equals(pour.below(2).relative(stem))) continue;
			if (matches(pour, stem, p -> {
				if (!level.hasChunkAt(p)) return false;
				BlockState state = level.getBlockState(p);
				return state.isAir() || state.is(Blocks.WATER);
			}, p -> level.hasChunkAt(p) && isDrySolid(level.getBlockState(p)))) {
				return true;
			}
		}
		return false;
	}

	/** The stem points away from the raised pour support; the crossbar is perpendicular. */
	static boolean matches(BlockPos pour, Direction stem, Predicate<BlockPos> open, Predicate<BlockPos> solid) {
		if (stem.getAxis() != Direction.Axis.Z && stem.getAxis() != Direction.Axis.X) return false;
		BlockPos support = pour.below();
		if (!solid.test(support)) return false;
		BlockPos center = support.below().relative(stem);
		BlockPos crossA = center.relative(stem.getClockWise());
		BlockPos crossB = center.relative(stem.getCounterClockWise());
		List<BlockPos> cells = List.of(center, crossA, crossB, center.relative(stem));
		for (BlockPos cell : cells) {
			if (!open.test(cell) || !open.test(cell.above()) || !solid.test(cell.below())) return false;
			for (Direction side : Direction.Plane.HORIZONTAL) {
				BlockPos neighbor = cell.relative(side);
				if (!cells.contains(neighbor) && !solid.test(neighbor)) return false;
			}
		}
		return true;
	}

	private static boolean isDrySolid(BlockState state) {
		return state.getFluidState().isEmpty() && MiteBlockSolidity.isSolid(state) && MiteBlockFluids.blocksFluids(state)
				&& !state.is(MiteBlocks.MANTLE) && !state.is(MiteBlocks.CORE);
	}
}
