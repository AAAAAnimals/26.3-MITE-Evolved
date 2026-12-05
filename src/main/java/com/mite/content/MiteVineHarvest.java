package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class MiteVineHarvest {
	private MiteVineHarvest() {}

	/** of:2651-2657. Caller has already checked vine state and the harvester. */
	public static boolean canSilkHarvest(BlockState state, ItemInstance tool) {
		return MiteEnchantments.canSilkHarvestBlock(state, tool);
	}

	public static int units(BlockState state) {
		return MiteVineSpread.numVines(MiteVineSpread.metadataOf(state));
	}

	/** arm:318-346, aqz:1302-1338. Each guaranteed roll is followed by its position draws. */
	public static void spawnUnits(ServerLevel level, BlockPos pos, BlockState state) {
		int units = units(state);
		for (int i = 0; i < units; i++) {
			if (level.getRandom().nextFloat() < 1.0F) {
				Block.popResource(level, pos, new ItemStack(Items.VINE));
			}
		}
	}
}
