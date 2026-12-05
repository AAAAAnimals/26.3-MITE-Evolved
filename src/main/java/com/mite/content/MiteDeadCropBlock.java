package com.mite.content;

import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** BlockCropsDead and its root-crop subclasses: no growth, fertilization or drops. */
public final class MiteDeadCropBlock extends CropBlock {
	public MiteDeadCropBlock(BlockBehaviour.Properties properties) { super(properties); }
	@Override public int getMaxAge() { return 7; }
	@Override public boolean isRandomlyTicking(net.minecraft.world.level.block.state.BlockState state) { return false; }
	@Override public void randomTick(net.minecraft.world.level.block.state.BlockState state,
			net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource random) {}
	@Override public boolean isValidBonemealTarget(net.minecraft.world.level.LevelReader level,
			net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
			net.minecraft.world.level.block.BonemealSource source) { return false; }
}
