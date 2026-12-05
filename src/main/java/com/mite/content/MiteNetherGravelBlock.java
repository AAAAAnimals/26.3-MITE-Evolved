package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** R196 aoo metadata 2 (nether gravel): BlockFalling with the nether_gravel texture. */
public final class MiteNetherGravelBlock extends FallingBlock {
	public MiteNetherGravelBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}
	@Override public int getDustColor(BlockState state, BlockGetter level, BlockPos pos) {
		return 0x6B4A44;
	}
}
