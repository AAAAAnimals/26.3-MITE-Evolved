package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Separate R196 id-91 lit pumpkin carrier; lit identity is the block, not a LIT property. */
public final class MiteR196LitDirectionalPumpkinBlock extends HorizontalDirectionalBlock {
	public MiteR196LitDirectionalPumpkinBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
	}

	@Override
	protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
		builder.add(FACING);
	}

	/** R196 apy metadata: 0=south, 1=west, 2=north, 3=east. */
	public static BlockState stateForMetadata(BlockState defaultState, int metadata) {
		Direction direction = switch (metadata) {
			case 0 -> Direction.SOUTH;
			case 1 -> Direction.WEST;
			case 2 -> Direction.NORTH;
			case 3 -> Direction.EAST;
			default -> throw new IllegalArgumentException("Invalid R196 lit pumpkin metadata: " + metadata);
		};
		return defaultState.setValue(FACING, direction);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	public static int metadataForState(BlockState state) {
		return switch (state.getValue(FACING)) {
			case SOUTH -> 0;
			case WEST -> 1;
			case NORTH -> 2;
			case EAST -> 3;
			default -> throw new IllegalArgumentException("R196 lit pumpkin facing must be horizontal");
		};
	}

	/** Same apy onPlace/golem lifecycle as ordinary pumpkin; lit identity remains separate. */
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!oldState.is(state.getBlock())) {
			MiteJackOLantern.scheduleIfFlooded(state, level, pos);
			MitePumpkinGolem.trySpawn(level, pos);
		}
	}
}
