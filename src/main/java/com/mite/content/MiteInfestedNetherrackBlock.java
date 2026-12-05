package com.mite.content;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** R196 aqs id 97 / metadata 3: monsterStoneEgg hosted by netherrack. */
public final class MiteInfestedNetherrackBlock extends InfestedBlock {
	public MiteInfestedNetherrackBlock(BlockBehaviour.Properties properties) {
		super(Blocks.NETHERRACK, properties);
	}

	@Override
	protected void spawnAfterBreak(BlockState state, ServerLevel level, BlockPos pos,
			ItemStack tool, boolean dropExperience) {
		// Player mining is dispatched by R196BlockDropPosMixin, which has the breaker.
	}
}
