package com.mite.mixin;

import com.mite.content.MiteSilverfishHost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** aqs:12 sets random ticking; aqs:164-185 performs the natural metadata conversion. */
@Mixin(InfestedBlock.class)
public abstract class R196InfestedNaturalTickMixin extends Block {
	protected R196InfestedNaturalTickMixin(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return true;
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		MiteSilverfishHost.naturalTick(level, pos, state);
	}
}
