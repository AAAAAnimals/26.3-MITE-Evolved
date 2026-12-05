package com.mite.content;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** BlockGoldOre:19-25,57-58: subtype2 is this block; bit1 records entity placement. */
public final class MiteNetherGoldOreBlock extends Block {
	public static final BooleanProperty PLACED = BooleanProperty.create("placed");
	public MiteNetherGoldOreBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(PLACED, false));
	}
	@Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PLACED);
	}
	@Override public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(PLACED, true);
	}
}
